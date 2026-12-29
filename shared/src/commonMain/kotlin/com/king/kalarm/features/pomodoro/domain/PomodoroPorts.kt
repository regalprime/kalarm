package com.king.kalarm.features.pomodoro.domain

import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow

data class FocusStats(val sessions: Int = 0, val minutes: Int = 0)

/** Một phiên tập trung đã hoàn thành. */
data class FocusSession(val id: Long, val finishedAt: Instant, val minutes: Int)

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

/** Nhắc người dùng ngay cả khi app không mở. */
interface PomodoroReminder {
    /** Đồng bộ lịch nhắc và thông báo với trạng thái hiện tại. */
    fun update(state: PomodoroState)

    fun notifyFinished(finished: PomodoroPhase, next: PomodoroPhase)
}
