package com.king.kalarm.features.alarm.data

import com.king.kalarm.features.alarm.domain.Alarm
import com.king.kalarm.features.alarm.domain.AlarmRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomAlarmRepository(private val dao: AlarmDao) : AlarmRepository {

    // map ngoài biến đổi từng lần phát của Flow, map trong biến đổi từng phần tử của List.
    override fun observeAll(): Flow<List<Alarm>> =
        dao.observeAll().map { entities -> entities.map { it.toDomain() } }

    override suspend fun get(id: Long): Alarm? = dao.get(id)?.toDomain()

    override suspend fun save(alarm: Alarm): Long {
        val newId = dao.upsert(alarm.toEntity())
        // Khi cập nhật (không phải thêm mới), upsert trả về -1 nên giữ id cũ.
        return if (alarm.id == 0L) newId else alarm.id
    }

    override suspend fun delete(id: Long) = dao.delete(id)
}
