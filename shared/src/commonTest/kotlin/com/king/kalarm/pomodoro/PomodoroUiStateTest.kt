package com.king.kalarm.pomodoro

import com.king.kalarm.features.pomodoro.domain.FocusStats
import com.king.kalarm.features.pomodoro.domain.PomodoroSettings
import com.king.kalarm.features.pomodoro.domain.PomodoroState
import com.king.kalarm.features.pomodoro.presentation.toClockText
import com.king.kalarm.features.pomodoro.presentation.toUiState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

class PomodoroUiStateTest {
    private val now = Instant.parse("2026-01-05T12:00:00Z")
    private val settings = PomodoroSettings()

    @Test
    fun `dang chay thi tinh thoi gian con lai va khong bao gio am`() {
        val running = PomodoroState().start(now, settings)
        val ui = running.toUiState(now + 5.minutes, settings, FocusStats())
        assertEquals(20.minutes, ui.remaining)
        assertEquals(0.8f, ui.progress)
        assertEquals(Duration.ZERO, running.toUiState(now + 1.hours, settings, FocusStats()).remaining)
    }

    @Test
    fun `dong ho lam tron len giay`() {
        assertEquals("25:00", (25.minutes - 10.milliseconds).toClockText())
        assertEquals("00:01", 1.milliseconds.toClockText())
        assertEquals("180:00", 3.hours.toClockText())
    }
}
