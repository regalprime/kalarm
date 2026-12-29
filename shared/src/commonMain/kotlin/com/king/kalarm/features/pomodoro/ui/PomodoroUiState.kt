package com.king.kalarm.features.pomodoro.ui

import com.king.kalarm.features.pomodoro.domain.model.FocusStats
import com.king.kalarm.features.pomodoro.domain.model.PomodoroPhase
import com.king.kalarm.features.pomodoro.domain.model.PomodoroSettings
import com.king.kalarm.features.pomodoro.domain.model.PomodoroState
import com.king.kalarm.features.pomodoro.domain.model.TimerStatus
import kotlin.time.Duration
import kotlin.time.Instant

/** Mọi thứ màn hình cần để vẽ, đã tính sẵn. Màn hình không phải suy nghĩ gì thêm. */
data class PomodoroUiState(
    val phase: PomodoroPhase = PomodoroPhase.Focus,
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
    val remaining: Duration = Duration.ZERO,
    /** Phần thời gian còn lại, từ 1 (đầy) về 0 (hết giờ). */
    val progress: Float = 1f,
    val completedFocus: Int = 0,
    val settings: PomodoroSettings = PomodoroSettings(),
    val today: FocusStats = FocusStats(),
)

internal fun PomodoroState.toUiState(
    now: Instant,
    settings: PomodoroSettings,
    today: FocusStats,
): PomodoroUiState {
    // Khai báo tách cặp (destructuring): nhận hai giá trị một lúc.
    val (remaining, total) = when (timer) {
        TimerStatus.Idle -> settings.durationOf(phase).let { it to it }
        is TimerStatus.Running -> (timer.endsAt - now).coerceAtLeast(Duration.ZERO) to timer.total
        is TimerStatus.Paused -> timer.remaining to timer.total
    }
    return PomodoroUiState(
        phase = phase,
        isRunning = timer is TimerStatus.Running,
        isPaused = timer is TimerStatus.Paused,
        remaining = remaining,
        progress = (remaining / total).toFloat(),
        completedFocus = completedFocus,
        settings = settings,
        today = today,
    )
}

/** 25 phút -> "25:00". Làm tròn lên để vừa bấm bắt đầu không nhảy ngay xuống 24:59. */
internal fun Duration.toClockText(): String {
    val seconds = (inWholeMilliseconds + 999) / 1000
    return "${(seconds / 60).toString().padStart(2, '0')}:${(seconds % 60).toString().padStart(2, '0')}"
}
