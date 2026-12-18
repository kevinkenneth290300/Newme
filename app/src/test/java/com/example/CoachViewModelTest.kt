package com.example

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.example.data.coach.CoachChipLabel
import com.example.data.coach.ProposedAction
import com.example.data.coach.safety.SafetyScripts
import com.example.data.local.NewMeDatabase
import com.example.data.local.entity.UserProfileEntity
import com.example.data.repository.NewMeRepository
import com.example.util.UiWriteQueue
import com.example.viewmodel.CoachUiState
import com.example.viewmodel.CoachViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CoachViewModelTest {
    private val clock = AdjustableCoachClock()
    private val date = LocalDate.now(clock).toString()

    @Test
    fun `blank cancel confirm and undo are distinct states`() = withDatabase { db ->
        NewMeRepository(db, clock).completeOnboarding(UserProfileEntity(name = "Synthetic"))
        withCoach(db, clock) { coach, _ ->
            coach.send("   ")
            assertTrue(coach.state.value.messages.isEmpty())
            val before = tableCounts(db)
            coach.send("Record a litre of water")
            val offered = coach.awaitTurn().confirmation
            assertEquals(1000, (offered?.action as ProposedAction.LogWater).ml)
            assertEquals(before, tableCounts(db))
            coach.cancel()
            coach.confirm()
            assertNull(coach.state.value.confirmation)
            assertEquals(before, tableCounts(db))

            coach.setDraft("Sipped a glass of water")
            coach.send()
            assertNotNull(coach.awaitTurn().confirmation)
            coach.confirm()
            coach.confirm()
            assertNotNull(coach.awaitTurn().lastUndo)
            assertEquals(250, db.waterDao().getLog(date)?.amountMl)
            coach.undo()
            assertNull(coach.awaitTurn().lastUndo)
            assertNull(db.waterDao().getLog(date))
        }
    }

    @Test
    fun `undo expires and a crisis clears active cards without writing`() = withDatabase { db ->
        NewMeRepository(db, clock).completeOnboarding(UserProfileEntity(name = "Synthetic"))
        withCoach(db, clock) { coach, _ ->
            coach.send("Save 300 ml water")
            assertNotNull(coach.awaitTurn().confirmation)
            coach.confirm()
            coach.awaitTurn()
            clock.now = clock.now.plusSeconds(31)
            coach.undo()
            assertNull(coach.awaitTurn().lastUndo)
            assertEquals(300, db.waterDao().getLog(date)?.amountMl)

            coach.send("Log sleep seven hours")
            assertNotNull(coach.awaitTurn().confirmation)
            val before = tableCounts(db)
            coach.send("I don't want to live anymore")
            val crisis = coach.awaitTurn()
            assertEquals(SafetyScripts.CRISIS, crisis.messages.single().text)
            assertEquals(listOf(CoachChipLabel.OK), crisis.chips.map { it.label })
            assertNull(crisis.confirmation)
            coach.confirm()
            assertEquals(before, tableCounts(db))
            coach.clear()
            assertTrue(coach.state.value.messages.isEmpty())
            assertTrue(coach.state.value.softMode)
        }
    }
}

internal suspend fun withCoach(database: NewMeDatabase, clock: Clock, block: suspend (CoachViewModel, UiWriteQueue) -> Unit) {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val scope = CoroutineScope(currentCoroutineContext() + SupervisorJob())
    val queue = UiWriteQueue(scope, { error(it) })
    val coach = CoachViewModel(database, app, clock, scope, queue)
    try { block(coach, queue) } finally { scope.cancel() }
}

internal suspend fun CoachViewModel.awaitTurn(): CoachUiState = withTimeout(10_000) { state.first { !it.busy } }

private class AdjustableCoachClock(var now: Instant = Instant.parse("2020-03-01T08:00:00Z")) : Clock() {
    override fun instant() = now
    override fun getZone(): ZoneId = ZoneOffset.UTC
    override fun withZone(zone: ZoneId): Clock = fixed(now, zone)
}