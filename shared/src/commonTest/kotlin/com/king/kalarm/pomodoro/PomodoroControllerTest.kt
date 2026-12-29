package com.king.kalarm.pomodoro

import com.king.kalarm.FakeTime
import com.king.kalarm.features.pomodoro.domain.PomodoroController
import com.king.kalarm.features.pomodoro.domain.model.FocusSession
import com.king.kalarm.features.pomodoro.domain.model.FocusStats
import com.king.kalarm.features.pomodoro.domain.model.PomodoroPhase
import com.king.kalarm.features.pomodoro.domain.model.PomodoroSettings
import com.king.kalarm.features.pomodoro.domain.model.PomodoroState
import com.king.kalarm.features.pomodoro.domain.repository.PomodoroRepository
import com.king.kalarm.features.pomodoro.domain.system.PomodoroReminder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest

private class FakePomodoroRepository : PomodoroRepository {
    override fun observeSessions(): Flow<List<FocusSession>> = flowOf(emptyList())

    override val state = MutableStateFlow(PomodoroState())
    override val settings = MutableStateFlow(PomodoroSettings())
    val sessions = mutableListOf<Pair<Instant, Int>>()
    override suspend fun saveState(state: PomodoroState) { this.state.value = state }
    override suspend fun saveSettings(settings: PomodoroSettings) { this.settings.value = settings }
    override suspend fun addFocusSession(finishedAt: Instant, minutes: Int) { sessions += finishedAt to minutes }
    override fun observeStatsSince(start: Instant) = flowOf(FocusStats())
}

private class FakeReminder : PomodoroReminder {
    val finished = mutableListOf<PomodoroPhase>()
    override fun update(state: PomodoroState) = Unit
    override fun notifyFinished(finished: PomodoroPhase, next: PomodoroPhase) { this.finished += finished }
}

class PomodoroControllerTest {
    private val start = Instant.parse("2026-01-05T12:00:00Z")
    private val repository = FakePomodoroRepository()
    private val reminder = FakeReminder()
    private val time = FakeTime(start)
    private val controller = PomodoroController(repository, reminder, time)

    @Test
    fun `chua het gio thi khong lam gi`() = runTest {
        controller.start()
        time.current = start + 24.minutes
        controller.completeIfDue()
        assertEquals(PomodoroPhase.Focus, repository.state.value.phase)
        assertEquals(emptyList(), reminder.finished)
    }

    @Test
    fun `nhieu noi cung bao het gio thi chi tinh mot lan`() = runTest {
        controller.start()
        time.current = start + 30.minutes
        repeat(3) { launch { controller.completeIfDue() } }
        testScheduler.advanceUntilIdle()

        assertEquals(listOf(start + 25.minutes to 25), repository.sessions)
        assertEquals(listOf(PomodoroPhase.Focus), reminder.finished)
        assertEquals(PomodoroPhase.ShortBreak, repository.state.value.phase)
    }
}
