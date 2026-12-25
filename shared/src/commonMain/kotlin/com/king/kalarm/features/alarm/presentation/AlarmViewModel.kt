package com.king.kalarm.features.alarm.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.king.kalarm.features.alarm.domain.Alarm
import com.king.kalarm.features.alarm.domain.AlarmRepository
import com.king.kalarm.features.alarm.domain.AlarmSchedule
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

/** @property ringsIn còn bao lâu thì reo; null nếu đang tắt. */
data class AlarmItem(val alarm: Alarm, val ringsIn: Duration?)

data class AlarmUiState(
    val isSupported: Boolean,
    val isLoading: Boolean = true,
    val items: List<AlarmItem> = emptyList(),
)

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
    val uiState: StateFlow<AlarmUiState> = combine(repository.observeAll(), ticks) { alarms, _ ->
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

    fun onSave(id: Long, label: String, schedule: AlarmSchedule) {
        viewModelScope.launch { saveAlarm(id, label, schedule) }
    }

    fun onToggle(alarm: Alarm, enabled: Boolean) {
        viewModelScope.launch { setAlarmEnabled(alarm, enabled) }
    }

    fun onDelete(id: Long) {
        viewModelScope.launch { deleteAlarm(id) }
    }
}

private fun Duration.floorToMinutes(): Duration = (inWholeMinutes * 60).seconds
