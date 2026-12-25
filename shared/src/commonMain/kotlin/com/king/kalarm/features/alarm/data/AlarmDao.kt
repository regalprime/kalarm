package com.king.kalarm.features.alarm.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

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

/** Chỉ cần khai báo; Room đọc các annotation và sinh code lúc build. */
@Dao
interface AlarmDao {
    @Query("SELECT * FROM alarms ORDER BY id DESC")
    fun observeAll(): Flow<List<AlarmEntity>>

    @Query("SELECT * FROM alarms WHERE id = :id")
    suspend fun get(id: Long): AlarmEntity?

    @Upsert
    suspend fun upsert(alarm: AlarmEntity): Long

    @Query("DELETE FROM alarms WHERE id = :id")
    suspend fun delete(id: Long)
}
