package com.king.kalarm.features.alarm.presentation

import com.king.kalarm.features.alarm.domain.Alarm
import com.king.kalarm.features.alarm.domain.AlarmSchedule

/** Những việc người dùng làm trên màn hình báo thức. */
sealed interface AlarmEvent {
    /** id = 0 là tạo mới. */
    data class Saved(val id: Long, val label: String, val schedule: AlarmSchedule) : AlarmEvent
    data class Toggled(val alarm: Alarm, val enabled: Boolean) : AlarmEvent
    data class Deleted(val id: Long) : AlarmEvent
}
