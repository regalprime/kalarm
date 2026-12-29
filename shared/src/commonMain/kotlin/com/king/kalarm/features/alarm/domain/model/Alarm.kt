package com.king.kalarm.features.alarm.domain.model

import kotlin.time.Instant

/**
 * Một báo thức.
 *
 * `data class` tự sinh equals, hashCode, toString và copy.
 * `val` nghĩa là không đổi được sau khi tạo; muốn "sửa" thì tạo bản sao bằng copy(...).
 *
 * @property id 0 nghĩa là chưa lưu vào database.
 * @property triggerAt thời điểm sẽ reo. Dấu `?` cho phép null: null nghĩa là đang tắt.
 */
data class Alarm(
    val id: Long = 0,
    val label: String,
    val schedule: AlarmSchedule,
    val triggerAt: Instant?,
) {
    // Suy ra từ triggerAt thay vì lưu thêm một biến: hai thông tin không thể mâu thuẫn nhau.
    val isEnabled: Boolean get() = triggerAt != null
}
