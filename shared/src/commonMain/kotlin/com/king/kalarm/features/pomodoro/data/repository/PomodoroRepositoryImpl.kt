package com.king.kalarm.features.pomodoro.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import com.king.kalarm.features.pomodoro.data.local.FocusSessionDao
import com.king.kalarm.features.pomodoro.data.local.FocusSessionEntity
import com.king.kalarm.features.pomodoro.data.local.toSettings
import com.king.kalarm.features.pomodoro.data.local.toState
import com.king.kalarm.features.pomodoro.data.local.write
import com.king.kalarm.features.pomodoro.domain.model.FocusSession
import com.king.kalarm.features.pomodoro.domain.model.FocusStats
import com.king.kalarm.features.pomodoro.domain.model.PomodoroSettings
import com.king.kalarm.features.pomodoro.domain.model.PomodoroState
import com.king.kalarm.features.pomodoro.domain.repository.PomodoroRepository
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** Che giấu việc dữ liệu nằm ở hai nơi: DataStore (trạng thái, cài đặt) và Room (lịch sử). */
class PomodoroRepositoryImpl(
    private val preferences: DataStore<Preferences>,
    private val sessions: FocusSessionDao,
) : PomodoroRepository {

    // DataStore phát lại mỗi khi BẤT KỲ khóa nào đổi; distinctUntilChanged bỏ các giá trị trùng.
    override val state: Flow<PomodoroState> =
        preferences.data.map { it.toState() }.distinctUntilChanged()

    override val settings: Flow<PomodoroSettings> =
        preferences.data.map { it.toSettings() }.distinctUntilChanged()

    override suspend fun saveState(state: PomodoroState) {
        preferences.edit { it.write(state) }
    }

    override suspend fun saveSettings(settings: PomodoroSettings) {
        preferences.edit { it.write(settings) }
    }

    override suspend fun addFocusSession(finishedAt: Instant, minutes: Int) =
        sessions.insert(
            FocusSessionEntity(finishedAtMillis = finishedAt.toEpochMilliseconds(), minutes = minutes),
        )

    override fun observeStatsSince(start: Instant): Flow<FocusStats> =
        sessions.observeStatsSince(start.toEpochMilliseconds())
            .map { FocusStats(sessions = it.sessions, minutes = it.minutes) }

    override fun observeSessions(): Flow<List<FocusSession>> =
        sessions.observeAll().map { rows ->
            rows.map { FocusSession(it.id, Instant.fromEpochMilliseconds(it.finishedAtMillis), it.minutes) }
        }
}
