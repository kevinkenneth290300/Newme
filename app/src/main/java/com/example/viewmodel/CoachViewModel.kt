package com.example.viewmodel

import android.app.Application
import com.example.R
import com.example.data.coach.*
import com.example.data.local.NewMeDatabase
import com.example.data.model.DayPart
import com.example.util.UiWriteQueue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import java.time.LocalTime

data class CoachMessage(val id: Long, val text: String, val fromUser: Boolean, val cards: List<CoachCard> = emptyList())
data class CoachConfirmation(val id: String, val action: ProposedAction)
data class CoachUndo(val token: UndoToken, val expiresAt: Long)

data class CoachUiState(
    val messages: List<CoachMessage> = emptyList(),
    val chips: List<CoachChip> = emptyList(),
    val draft: String = "",
    val confirmation: CoachConfirmation? = null,
    val lastUndo: CoachUndo? = null,
    val softMode: Boolean = false,
    val busy: Boolean = false
)

class CoachViewModel internal constructor(
    private val database: NewMeDatabase,
    private val application: Application,
    private val clock: Clock,
    private val scope: CoroutineScope,
    writes: UiWriteQueue,
    private val brain: CoachBrain
) {
    constructor(database: NewMeDatabase, application: Application, clock: Clock, scope: CoroutineScope, writes: UiWriteQueue) :
        this(database, application, clock, scope, writes, RuleBrain(database, clock))

    private val actions = CoachActions(database, clock, writes)
    private val conversation = ConversationState()
    private val _state = MutableStateFlow(CoachUiState(chips = starterChips()))
    val state = _state.asStateFlow()
    private var nextMessageId = 0L
    private var nextActionId = 0L
    private var undoTimer: Job? = null

    fun open() {
        if (_state.value.messages.isNotEmpty() || conversation.softMode) return
        _state.update { it.copy(chips = starterChips()) }
        scope.launch {
            val latest = try {
                database.bodyMeasurementDao().getLatestMeasurement()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                null
            }
            if (latest != null && latest.date <= LocalDate.now(clock).toString() && latest.weightKg.isFinite() && latest.weightKg > 0) {
                _state.update { current ->
                    if (current.messages.isEmpty() && !current.softMode) current.copy(chips = starterChips() + CoachTemplates.weight) else current
                }
            }
        }
    }

    fun setDraft(text: String) = _state.update { it.copy(draft = text.take(INPUT_LIMIT)) }

    fun send(text: String = _state.value.draft) {
        val input = text.trim().take(INPUT_LIMIT)
        if (_state.value.busy || input.isBlank()) return
        _state.update { it.copy(draft = "", confirmation = null, chips = emptyList()) }
        append(CoachMessage(++nextMessageId, input, fromUser = true))
        runTurn {
            val turn = brain.handle(input, conversation)
            if (turn.undoRequested) {
                undoLatest()
            } else {
                val confirmation = turn.proposed?.let(::prepare)
                if (turn.safety && turn.softMode) {
                    undoTimer?.cancel()
                    _state.update { it.copy(messages = emptyList(), lastUndo = null) }
                }
                _state.update { it.copy(chips = turn.chips, confirmation = confirmation, softMode = turn.softMode) }
                assistant(turn.text, turn.cards.filterNot { it is CoachCard.Confirmation })
            }
        }
    }

    fun tapChip(chip: CoachChip) {
        if (_state.value.busy) return
        if (chip.label == CoachChipLabel.OK) _state.update { it.copy(chips = emptyList()) }
        else send(chip.utterance)
    }

    fun offerMeal(action: ProposedAction.LogFood) {
        if (_state.value.busy || _state.value.softMode || action.validate() != null) return
        conversation.pending = null
        _state.update { it.copy(confirmation = prepare(action), chips = emptyList()) }
    }

    fun confirm() {
        val pending = _state.value.confirmation ?: return
        if (_state.value.busy || conversation.lastProposedActionId != pending.id) return
        clearConfirmation()
        runTurn {
            when (val result = actions.execute(pending.action, pending.id)) {
                is ExecuteResult.Done -> {
                    startUndo(result.undoToken)
                    assistant(CoachTemplates.SAVED)
                }
                is ExecuteResult.Rejected -> assistant(result.reason)
            }
        }
    }

    fun cancel() {
        if (_state.value.busy || _state.value.confirmation == null) return
        clearConfirmation()
        assistant(application.getString(R.string.coach_not_saved))
    }

    fun undo() {
        if (!_state.value.busy) runTurn { undoLatest() }
    }

    fun clear() {
        if (_state.value.busy) return
        undoTimer?.cancel()
        conversation.pending = null
        conversation.lastProposedActionId = null
        _state.value = CoachUiState(chips = starterChips(), softMode = conversation.softMode)
        open()
    }

    private fun startUndo(token: UndoToken) {
        undoTimer?.cancel()
        val undo = CoachUndo(token, clock.millis() + UNDO_MILLIS)
        _state.update { it.copy(lastUndo = undo) }
        undoTimer = scope.launch {
            delay(UNDO_MILLIS)
            _state.update { if (it.lastUndo == undo) it.copy(lastUndo = null) else it }
        }
    }

    private suspend fun undoLatest() {
        val undo = _state.value.lastUndo?.takeIf { clock.millis() < it.expiresAt }
        if (undo == null) {
            _state.update { it.copy(lastUndo = null) }
            assistant(application.getString(R.string.coach_nothing_to_undo))
            return
        }
        when (val result = actions.undo(undo.token)) {
            is ExecuteResult.Done -> {
                undoTimer?.cancel()
                _state.update { it.copy(lastUndo = null) }
                assistant(CoachTemplates.UNDONE)
            }
            is ExecuteResult.Rejected -> assistant(result.reason)
        }
    }

    private fun prepare(action: ProposedAction): CoachConfirmation = CoachConfirmation((++nextActionId).toString(), action)
        .also { conversation.lastProposedActionId = it.id }

    private fun clearConfirmation() {
        conversation.lastProposedActionId = null
        _state.update { it.copy(confirmation = null) }
    }

    private fun starterChips(): List<CoachChip> = when (DayPart.at(LocalTime.now(clock).hour)) {
        DayPart.MORNING, DayPart.MIDDAY -> listOf(CoachTemplates.plan, CoachTemplates.workout, CoachTemplates.water)
        DayPart.EVENING, DayPart.NIGHT -> listOf(CoachTemplates.dinner, CoachTemplates.missed, CoachTemplates.water)
    }

    private fun runTurn(block: suspend () -> Unit) {
        _state.update { it.copy(busy = true) }
        scope.launch {
            try {
                block()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                conversation.pending = null
                assistant(application.getString(R.string.coach_error))
            } finally {
                _state.update { it.copy(busy = false) }
            }
        }
    }

    private fun assistant(text: String, cards: List<CoachCard> = emptyList()) = append(CoachMessage(++nextMessageId, text, fromUser = false, cards))
    private fun append(message: CoachMessage) = _state.update { it.copy(messages = (it.messages + message).takeLast(MESSAGE_LIMIT)) }

    private companion object {
        const val INPUT_LIMIT = 500
        const val MESSAGE_LIMIT = 100
        const val UNDO_MILLIS = 30_000L
    }
}