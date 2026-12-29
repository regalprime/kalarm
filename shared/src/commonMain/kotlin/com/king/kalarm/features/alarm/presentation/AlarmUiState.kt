package com.king.kalarm.features.alarm.presentation

import com.king.kalarm.features.alarm.domain.Alarm
import kotlin.time.Duration

/** @property ringsIn còn bao lâu thì reo; null nếu đang tắt. */
data class AlarmItem(val alarm: Alarm, val ringsIn: Duration?)

/** Mọi thứ màn hình báo thức cần để vẽ. */
data class AlarmUiState(
    val isSupported: Boolean,
    val isLoading: Boolean = true,
    val items: List<AlarmItem> = emptyList(),
)
