package com.king.kalarm.features.focus_tracking.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.king.kalarm.core.TimeProvider
import com.king.kalarm.features.pomodoro.domain.repository.PomodoroRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.minus
import kotlinx.datetime.toLocalDateTime

class FocusTrackingViewModel(
    repository: PomodoroRepository,
    time: TimeProvider,
) : ViewModel() {

    val state: StateFlow<FocusTrackingUiState> = repository.observeSessions()
        .map { sessions ->
            // Tính "hôm nay" mỗi lần dữ liệu phát lại, để qua nửa đêm vẫn đúng khi mở lại tab.
            val today = time.now().toLocalDateTime(time.zone()).date
            FocusTrackingUiState(
                isLoading = false,
                today = today,
                yesterday = today.minus(1, DateTimeUnit.DAY),
                days = sessions.groupByDay(time.zone()),
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), FocusTrackingUiState())
}
