package com.king.kalarm.features.pomodoro.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.king.kalarm.core.TimeProvider
import com.king.kalarm.features.pomodoro.domain.FocusStats
import com.king.kalarm.features.pomodoro.domain.PomodoroController
import com.king.kalarm.features.pomodoro.domain.PomodoroPhase
import com.king.kalarm.features.pomodoro.domain.PomodoroRepository
import com.king.kalarm.features.pomodoro.domain.PomodoroSettings
import com.king.kalarm.features.pomodoro.domain.PomodoroState
import com.king.kalarm.features.pomodoro.domain.TimerStatus
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.launch
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toLocalDateTime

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

/**
 * Cầu nối giữa domain và giao diện. ViewModel sống qua việc xoay màn hình.
 *
 * Dữ liệu chảy một chiều: màn hình gọi hàm -> trạng thái đổi -> uiState phát giá trị mới
 * -> màn hình vẽ lại.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class PomodoroViewModel(
    private val controller: PomodoroController,
    private val time: TimeProvider,
    repository: PomodoroRepository,
) : ViewModel() {

    val uiState: StateFlow<PomodoroUiState> = combine(
        controller.state.withTicks(),
        controller.settings,
        repository.observeStatsSince(startOfToday()),
    ) { (state, now), settings, today ->
        state.toUiState(now, settings, today)
    }.stateIn(
        scope = viewModelScope,
        // Ngừng tính toán 5 giây sau khi màn hình biến mất, để đỡ tốn pin.
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PomodoroUiState(),
    )

    fun onStartPauseClick() {
        // Coroutine chạy trong viewModelScope tự hủy khi ViewModel bị hủy.
        viewModelScope.launch {
            if (uiState.value.isRunning) controller.pause() else controller.start()
        }
    }

    fun onResetClick() {
        viewModelScope.launch { controller.reset() }
    }

    fun onSkipClick() {
        viewModelScope.launch { controller.skip() }
    }

    fun onSettingsSave(settings: PomodoroSettings) {
        viewModelScope.launch { controller.updateSettings(settings) }
    }

    /**
     * Ghép mỗi trạng thái với giờ hiện tại, phát lại liên tục khi đồng hồ đang chạy.
     * transformLatest: có trạng thái mới thì hủy vòng lặp của trạng thái cũ.
     */
    private fun Flow<PomodoroState>.withTicks(): Flow<Pair<PomodoroState, Instant>> =
        transformLatest { state ->
            emit(state to time.now())
            while (state.timer is TimerStatus.Running) {
                if (state.isDue(time.now())) {
                    // launch riêng: completeIfDue đổi trạng thái, khiến vòng lặp này bị hủy.
                    viewModelScope.launch { controller.completeIfDue() }
                }
                delay(200.milliseconds)
                emit(state to time.now())
            }
        }

    private fun startOfToday(): Instant {
        val zone = time.zone()
        return time.now().toLocalDateTime(zone).date.atStartOfDayIn(zone)
    }
}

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
