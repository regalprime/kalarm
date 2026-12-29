package com.king.kalarm.pomodoro

import com.king.kalarm.features.pomodoro.domain.model.PomodoroPhase
import com.king.kalarm.features.pomodoro.domain.model.PomodoroSettings
import com.king.kalarm.features.pomodoro.domain.model.PomodoroState
import com.king.kalarm.features.pomodoro.domain.model.TimerStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

class PomodoroStateTest {
    private val now = Instant.parse("2026-01-05T12:00:00Z")
    private val settings = PomodoroSettings(sessionsBeforeLongBreak = 2)

    @Test
    fun `tam dung roi chay tiep giu nguyen thoi gian con lai`() {
        val paused = PomodoroState().start(now, settings).pause(now + 10.minutes)
        assertEquals(TimerStatus.Paused(15.minutes, 25.minutes), paused.timer)

        val resumed = paused.start(now + 1.hours, settings)
        assertEquals(TimerStatus.Running(now + 1.hours + 15.minutes, 25.minutes), resumed.timer)
    }

    @Test
    fun `du so phien thi nghi dai roi bat dau chu ky moi`() {
        val phases = generateSequence(PomodoroState()) { it.complete(now, settings) }
            .take(5).map { it.phase }.toList()
        assertEquals(
            listOf(
                PomodoroPhase.Focus, PomodoroPhase.ShortBreak,
                PomodoroPhase.Focus, PomodoroPhase.LongBreak,
                PomodoroPhase.Focus,
            ),
            phases,
        )
    }

    @Test
    fun `bo qua thi khong tinh phien`() {
        val next = PomodoroState().skip(now, settings)
        assertEquals(PomodoroState(PomodoroPhase.ShortBreak, completedFocus = 0), next)
    }

    @Test
    fun `tu dong chay phien ke tiep`() {
        val next = PomodoroState().complete(now, settings.copy(autoStartNext = true))
        assertEquals(TimerStatus.Running(now + 5.minutes, 5.minutes), next.timer)
    }

    @Test
    fun `cai dat sai thi bao loi`() {
        assertFailsWith<IllegalArgumentException> { PomodoroSettings(focusMinutes = 0) }
    }
}
