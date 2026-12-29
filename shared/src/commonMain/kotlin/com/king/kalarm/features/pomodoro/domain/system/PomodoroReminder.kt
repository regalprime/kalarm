package com.king.kalarm.features.pomodoro.domain.system

import com.king.kalarm.features.pomodoro.domain.model.PomodoroPhase
import com.king.kalarm.features.pomodoro.domain.model.PomodoroState

/** Nhắc người dùng ngay cả khi app không mở. */
interface PomodoroReminder {
    /** Đồng bộ lịch nhắc và thông báo với trạng thái hiện tại. */
    fun update(state: PomodoroState)

    fun notifyFinished(finished: PomodoroPhase, next: PomodoroPhase)
}
