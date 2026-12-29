package com.king.kalarm.features.alarm.ui

import com.king.kalarm.features.alarm.domain.model.Alarm
import com.king.kalarm.features.alarm.domain.model.AlarmSchedule

/** Những việc người dùng làm trên màn hình báo thức. */
sealed interface AlarmEvent {
    /** id = 0 là tạo mới. */
    data class Saved(val id: Long, val label: String, val schedule: AlarmSchedule) : AlarmEvent
    data class Toggled(val alarm: Alarm, val enabled: Boolean) : AlarmEvent
    data class Deleted(val id: Long) : AlarmEvent
}
