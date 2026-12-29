package com.king.kalarm.features.alarm.domain.repository

import com.king.kalarm.features.alarm.domain.model.Alarm
import kotlinx.coroutines.flow.Flow

/*
 * Domain nói "tôi CẦN gì", còn tầng ngoài quyết định "làm BẰNG gì".
 * Đây là Dependency Inversion (chữ D trong SOLID): domain không biết Room hay Android tồn tại.
 */

/** Nơi lưu báo thức. Bản thật dùng Room, bản trong test dùng Map. */
interface AlarmRepository {
    /** Flow là dòng dữ liệu: mỗi khi database đổi, danh sách mới tự được phát ra. */
    fun observeAll(): Flow<List<Alarm>>

    /** `suspend`: hàm có thể tạm dừng để chờ mà không làm đứng luồng giao diện. */
    suspend fun get(id: Long): Alarm?

    /** Thêm mới nếu id = 0, ngược lại cập nhật. Trả về id thật. */
    suspend fun save(alarm: Alarm): Long
    suspend fun delete(id: Long)
}
