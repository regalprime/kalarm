package com.king.kalarm.features.pomodoro.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface FocusSessionDao {
    @Insert
    suspend fun insert(session: FocusSessionEntity)

    // SUM của bảng rỗng là NULL nên cần COALESCE để đổi thành 0.
    @Query(
        "SELECT COUNT(*) AS sessions, COALESCE(SUM(minutes), 0) AS minutes " +
            "FROM focus_sessions WHERE finishedAtMillis >= :startMillis",
    )
    fun observeStatsSince(startMillis: Long): Flow<FocusStatsRow>

    @Query("SELECT * FROM focus_sessions ORDER BY finishedAtMillis DESC")
    fun observeAll(): Flow<List<FocusSessionEntity>>
}
