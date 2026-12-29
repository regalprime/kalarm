package com.king.kalarm.features.pomodoro.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.king.kalarm.core.TimeProvider
import com.king.kalarm.features.pomodoro.domain.PomodoroController
import com.king.kalarm.features.pomodoro.domain.model.PomodoroState
import com.king.kalarm.features.pomodoro.domain.model.TimerStatus
import com.king.kalarm.features.pomodoro.domain.repository.PomodoroRepository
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

    val state: StateFlow<PomodoroUiState> = combine(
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

    fun onEvent(event: PomodoroEvent) {
        // Coroutine chạy trong viewModelScope tự hủy khi ViewModel bị hủy.
        viewModelScope.launch {
            when (event) {
                PomodoroEvent.StartPauseClicked ->
                    if (state.value.isRunning) controller.pause() else controller.start()
                PomodoroEvent.ResetClicked -> controller.reset()
                PomodoroEvent.SkipClicked -> controller.skip()
                is PomodoroEvent.SettingsSaved -> controller.updateSettings(event.settings)
            }
        }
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
