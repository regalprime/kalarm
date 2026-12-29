package com.king.kalarm.features.pomodoro.domain.repository

import com.king.kalarm.features.pomodoro.domain.model.FocusSession
import com.king.kalarm.features.pomodoro.domain.model.FocusStats
import com.king.kalarm.features.pomodoro.domain.model.PomodoroSettings
import com.king.kalarm.features.pomodoro.domain.model.PomodoroState
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow

interface PomodoroRepository {
    val state: Flow<PomodoroState>
    val settings: Flow<PomodoroSettings>
    suspend fun saveState(state: PomodoroState)
    suspend fun saveSettings(settings: PomodoroSettings)

    suspend fun addFocusSession(finishedAt: Instant, minutes: Int)
    fun observeStatsSince(start: Instant): Flow<FocusStats>

    /** Toàn bộ lịch sử, phiên mới nhất đứng đầu. */
    fun observeSessions(): Flow<List<FocusSession>>
}
