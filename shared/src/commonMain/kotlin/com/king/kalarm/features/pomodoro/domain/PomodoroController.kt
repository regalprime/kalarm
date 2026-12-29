package com.king.kalarm.features.pomodoro.domain

import com.king.kalarm.core.TimeProvider
import com.king.kalarm.features.pomodoro.domain.model.PomodoroPhase
import com.king.kalarm.features.pomodoro.domain.model.PomodoroSettings
import com.king.kalarm.features.pomodoro.domain.model.PomodoroState
import com.king.kalarm.features.pomodoro.domain.model.TimerStatus
import com.king.kalarm.features.pomodoro.domain.repository.PomodoroRepository
import com.king.kalarm.features.pomodoro.domain.system.PomodoroReminder
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Điều phối Pomodoro: đọc trạng thái, áp dụng hành động, lưu, rồi cập nhật lịch nhắc.
 *
 * Báo thức tách thành nhiều use case, còn ở đây gộp vào một lớp vì mọi hành động cùng
 * đọc-sửa-ghi MỘT trạng thái và phải dùng chung một khóa.
 */
class PomodoroController(
    private val repository: PomodoroRepository,
    private val reminder: PomodoroReminder,
    private val time: TimeProvider,
) {
    val state: Flow<PomodoroState> = repository.state
    val settings: Flow<PomodoroSettings> = repository.settings

    // Giao diện và AlarmManager có thể cùng báo "hết giờ" một lúc. Mutex cho từng bên vào
    // lần lượt; bên vào sau thấy trạng thái đã đổi nên không làm gì, tránh tính hai lần.
    private val mutex = Mutex()

    suspend fun start() = change { state, settings -> state.start(time.now(), settings) }
    suspend fun pause() = change { state, _ -> state.pause(time.now()) }
    suspend fun reset() = change { state, _ -> state.reset() }
    suspend fun skip() = change { state, settings -> state.skip(time.now(), settings) }
    suspend fun updateSettings(settings: PomodoroSettings) = repository.saveSettings(settings)

    /** Chuyển pha nếu đã hết giờ. Gọi bao nhiêu lần cũng an toàn. */
    suspend fun completeIfDue() = mutex.withLock {
        val current = repository.state.first()
        val now = time.now()
        val timer = current.timer
        if (timer !is TimerStatus.Running || !current.isDue(now)) return@withLock

        val next = current.complete(now, repository.settings.first())
        repository.saveState(next)
        if (current.phase == PomodoroPhase.Focus) {
            repository.addFocusSession(timer.endsAt, timer.total.inWholeMinutes.toInt())
        }
        reminder.update(next)
        reminder.notifyFinished(finished = current.phase, next = next.phase)
    }

    /** Sau khi máy khởi động lại: xử lý phiên đã hết giờ và đặt lại lịch nhắc. */
    suspend fun restore() {
        completeIfDue()
        change { state, _ -> state }
    }

    // Tham số cuối là một hàm: "cho tôi biết cách biến trạng thái cũ thành mới".
    private suspend fun change(
        transform: (PomodoroState, PomodoroSettings) -> PomodoroState,
    ) = mutex.withLock {
        val next = transform(repository.state.first(), repository.settings.first())
        repository.saveState(next)
        reminder.update(next)
    }
}
