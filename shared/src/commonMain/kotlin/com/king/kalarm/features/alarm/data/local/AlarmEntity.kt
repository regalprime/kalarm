package com.king.kalarm.features.alarm.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Một dòng trong bảng alarms. Tách khỏi lớp Alarm của domain vì database chỉ lưu được
 * kiểu đơn giản, và để đổi cách lưu mà không ảnh hưởng nghiệp vụ.
 *
 * Đúng một trong hai cột afterMinutes / minuteOfDay có giá trị.
 */
@Entity(tableName = "alarms")
data class AlarmEntity(
    @PrimaryKey(autoGenerate = true) val id: Long,
    val label: String,
    val afterMinutes: Long?,
    val minuteOfDay: Int?,
    /** Mỗi bit là một thứ: bit 0 = thứ Hai ... bit 6 = Chủ nhật. */
    val repeatDaysMask: Int,
    val triggerAtMillis: Long?,
)
