package com.king.kalarm.features.pomodoro.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "focus_sessions")
data class FocusSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val finishedAtMillis: Long,
    val minutes: Int,
)

/** Kết quả của câu lệnh gộp (COUNT, SUM), không phải một bảng. */
data class FocusStatsRow(val sessions: Int, val minutes: Int)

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
