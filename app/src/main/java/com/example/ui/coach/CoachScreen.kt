package com.example.ui.coach

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.coach.CoachChipLabel
import com.example.data.coach.safety.SafetyScripts
import com.example.viewmodel.CoachMessage
import com.example.viewmodel.CoachViewModel

@Composable
internal fun CoachScreen(model: CoachViewModel, voiceAvailable: Boolean, onSpeak: (String) -> Unit, onDismiss: () -> Unit, onLogWeight: () -> Unit) {
    val state by model.state.collectAsStateWithLifecycle()
    val list = rememberLazyListState()
    val keyboard = LocalSoftwareKeyboardController.current
    var info by rememberSaveable { mutableStateOf<String?>(null) }
    val ready = !state.busy && state.draft.isNotBlank()
    val submit = { if (ready) { keyboard?.hide(); model.send() } }

    LaunchedEffect(model) { model.open() }
    LaunchedEffect(state.messages.lastOrNull()?.id, state.confirmation?.id) {
        val newest = if (state.confirmation != null) state.messages.size else state.messages.lastIndex
        if (newest >= 0) list.scrollToItem(newest)
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding().testTag("coach_screen")) {
                CoachHeader(onDismiss, { info = "support" }, { info = "about" }, model::clear, !state.busy)
                HorizontalDivider()
                LazyColumn(state = list, modifier = Modifier.fillMaxWidth().weight(1f).testTag("coach_messages"),
                    contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (state.messages.isEmpty() && state.confirmation == null) item {
                        Text(stringResource(R.string.coach_greeting), style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    items(state.messages, key = { it.id }) { message ->
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            CoachBubble(message, voiceAvailable, onSpeak, newest = message.id == state.messages.lastOrNull()?.id && state.confirmation == null)
                            for (card in message.cards) CoachResultCard(card, model::offerMeal, !state.busy)
                        }
                    }
                    state.confirmation?.let { confirmation ->
                        item(key = "confirmation:${confirmation.id}") {
                            CoachConfirmationCard(confirmation.action, !state.busy, model::confirm, model::cancel)
                        }
                    }
                }
                if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (state.chips.isNotEmpty()) LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(state.chips, key = { it.label }) { chip ->
                        AssistChip(onClick = { if (chip.label == CoachChipLabel.LOG_WEIGHT) onLogWeight() else model.tapChip(chip) },
                            label = { Text(stringResource(chip.label.labelRes())) }, enabled = !state.busy)
                    }
                }
                if (state.lastUndo != null) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.coach_undo_available), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                        TextButton(onClick = model::undo, enabled = !state.busy, modifier = Modifier.testTag("coach_undo")) {
                            Text(stringResource(R.string.undo))
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = state.draft, onValueChange = model::setDraft, label = { Text(stringResource(R.string.coach_message)) },
                        maxLines = 3, keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { submit() }), modifier = Modifier.weight(1f).testTag("coach_input"))
                    IconButton(onClick = submit, enabled = ready, modifier = Modifier.size(48.dp).testTag("coach_send")) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = stringResource(R.string.coach_send))
                    }
                }
            }
        }
    }
    if (info == "support") CoachInfoDialog(SafetyScripts.CRISIS, "coach_support_dialog", { info = null })
    if (info == "about") CoachInfoDialog(stringResource(R.string.coach_about_body), "coach_about_dialog", { info = null },
        stringResource(R.string.coach_about))
}

@Composable
private fun CoachHeader(close: () -> Unit, support: () -> Unit, about: () -> Unit, clear: () -> Unit, canClear: Boolean) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.coach_title), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
            IconButton(onClick = close) { Icon(Icons.Default.Close, stringResource(R.string.coach_close)) }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            FilledTonalButton(onClick = support, modifier = Modifier.testTag("coach_support")) {
                Icon(Icons.Default.FavoriteBorder, null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.coach_support))
            }
            Spacer(Modifier.weight(1f))
            IconButton(onClick = clear, enabled = canClear, modifier = Modifier.testTag("coach_clear")) {
                Icon(Icons.Default.DeleteOutline, stringResource(R.string.coach_clear))
            }
            IconButton(onClick = about, modifier = Modifier.testTag("coach_about")) {
                Icon(Icons.Default.Info, stringResource(R.string.coach_about))
            }
        }
    }
}

@Composable
private fun CoachBubble(message: CoachMessage, voiceAvailable: Boolean, onSpeak: (String) -> Unit, newest: Boolean) {
    val focus = remember { FocusRequester() }
    val label = stringResource(if (message.fromUser) R.string.coach_you_said else R.string.coach_says, message.text)
    val colors = MaterialTheme.colorScheme
    Box(Modifier.fillMaxWidth(), contentAlignment = if (message.fromUser) Alignment.CenterEnd else Alignment.CenterStart) {
        Surface(Modifier.fillMaxWidth(if (message.fromUser) 0.88f else 1f).focusRequester(focus).focusable()
            .semantics(mergeDescendants = true) {
                contentDescription = label
                if (newest && !message.fromUser) liveRegion = LiveRegionMode.Polite
            }, shape = RoundedCornerShape(8.dp),
            color = if (message.fromUser) colors.secondaryContainer else colors.surfaceVariant,
            contentColor = if (message.fromUser) colors.onSecondaryContainer else colors.onSurfaceVariant) {
            Column(Modifier.padding(12.dp)) {
                Text(message.text, style = MaterialTheme.typography.bodyMedium)
                if (!message.fromUser && voiceAvailable) IconButton(onClick = { onSpeak(message.text) }) {
                    Icon(Icons.AutoMirrored.Filled.VolumeUp, stringResource(R.string.coach_read_aloud))
                }
            }
        }
    }
    LaunchedEffect(newest) { if (newest && !message.fromUser) focus.requestFocus() }
}

@Composable
private fun CoachInfoDialog(text: String, tag: String, onClose: () -> Unit, title: String? = null) {
    AlertDialog(onDismissRequest = onClose, modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth(0.92f).testTag(tag),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = title?.let { { Text(it) } },
        text = { Text(text, Modifier.heightIn(max = 400.dp).verticalScroll(rememberScrollState())) },
        confirmButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.done)) } })
}

private fun CoachChipLabel.labelRes(): Int = when (this) {
    CoachChipLabel.PLAN -> R.string.coach_chip_plan
    CoachChipLabel.WORKOUT -> R.string.coach_chip_workout
    CoachChipLabel.DINNER -> R.string.coach_chip_dinner
    CoachChipLabel.MISSED -> R.string.coach_chip_missed
    CoachChipLabel.WATER -> R.string.log_water
    CoachChipLabel.WEIGHT -> R.string.coach_chip_weight
    CoachChipLabel.ADD_QUEST -> R.string.add_quest
    CoachChipLabel.LOG_WEIGHT -> R.string.log_weight
    CoachChipLabel.HELP -> R.string.coach_chip_help
    CoachChipLabel.OK -> R.string.coach_chip_ok
}