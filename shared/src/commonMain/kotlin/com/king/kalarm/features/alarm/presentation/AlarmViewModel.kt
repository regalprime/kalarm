package com.king.kalarm.features.alarm.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.king.kalarm.features.alarm.domain.AlarmRepository
import com.king.kalarm.features.alarm.domain.AlarmScheduler
import com.king.kalarm.features.alarm.domain.DeleteAlarm
import com.king.kalarm.features.alarm.domain.SaveAlarm
import com.king.kalarm.features.alarm.domain.SetAlarmEnabled
import com.king.kalarm.core.TimeProvider
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AlarmViewModel(
    repository: AlarmRepository,
    scheduler: AlarmScheduler,
    private val time: TimeProvider,
    private val saveAlarm: SaveAlarm,
    private val setAlarmEnabled: SetAlarmEnabled,
    private val deleteAlarm: DeleteAlarm,
) : ViewModel() {

    // Phát một tín hiệu mỗi giây để cập nhật dòng "Reo sau ...".
    private val ticks = flow {
        while (true) {
            emit(Unit)
            delay(1.seconds)
        }
    }

    // combine chạy lại khi MỘT TRONG HAI nguồn đổi: danh sách báo thức hoặc thời gian.
    // StateFlow bỏ qua giá trị trùng, nhưng ringsIn đổi liên tục nên làm tròn về phút
    // để màn hình chỉ vẽ lại mỗi phút.
    val state: StateFlow<AlarmUiState> = combine(repository.observeAll(), ticks) { alarms, _ ->
        val now = time.now()
        AlarmUiState(
            isSupported = scheduler.isSupported,
            isLoading = false,
            items = alarms.map { alarm -> AlarmItem(alarm, alarm.triggerAt?.let { (it - now).floorToMinutes() }) },
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AlarmUiState(isSupported = scheduler.isSupported),
    )

    fun onEvent(event: AlarmEvent) {
        viewModelScope.launch {
            when (event) {
                is AlarmEvent.Saved -> saveAlarm(event.id, event.label, event.schedule)
                is AlarmEvent.Toggled -> setAlarmEnabled(event.alarm, event.enabled)
                is AlarmEvent.Deleted -> deleteAlarm(event.id)
            }
        }
    }
}

private fun Duration.floorToMinutes(): Duration = (inWholeMinutes * 60).seconds
