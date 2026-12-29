package com.king.kalarm.pomodoro

import androidx.datastore.preferences.core.mutablePreferencesOf
import com.king.kalarm.features.pomodoro.data.local.toSettings
import com.king.kalarm.features.pomodoro.data.local.toState
import com.king.kalarm.features.pomodoro.data.local.write
import com.king.kalarm.features.pomodoro.domain.model.PomodoroPhase
import com.king.kalarm.features.pomodoro.domain.model.PomodoroSettings
import com.king.kalarm.features.pomodoro.domain.model.PomodoroState
import com.king.kalarm.features.pomodoro.domain.model.TimerStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

class PomodoroPreferencesTest {
    @Test
    fun `ghi lan luot tung trang thai vao cung mot noi van doc dung`() {
        val preferences = mutablePreferencesOf()
        assertEquals(PomodoroState(), preferences.toState())

        val states = listOf(
            PomodoroState(timer = TimerStatus.Running(Instant.fromEpochMilliseconds(5_000), 25.minutes)),
            PomodoroState(PomodoroPhase.LongBreak, TimerStatus.Paused(3.minutes, 15.minutes), 4),
            PomodoroState(PomodoroPhase.ShortBreak, TimerStatus.Idle, 1),
        )
        states.forEach {
            preferences.write(it)
            assertEquals(it, preferences.toState())
        }
    }

    @Test
    fun `cai dat`() {
        val preferences = mutablePreferencesOf()
        assertEquals(PomodoroSettings(), preferences.toSettings())
        val custom = PomodoroSettings(50, 10, 30, 3, autoStartNext = true)
        preferences.write(custom)
        assertEquals(custom, preferences.toSettings())
    }
}
