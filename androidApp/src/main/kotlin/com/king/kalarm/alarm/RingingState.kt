package com.king.kalarm.alarm

import com.king.kalarm.features.alarm.domain.model.Alarm
import kotlinx.coroutines.flow.MutableStateFlow

/** Báo thức đang reo, null nếu không có. Service ghi, Activity đọc. */
class RingingState {
    val alarm = MutableStateFlow<Alarm?>(null)
}
