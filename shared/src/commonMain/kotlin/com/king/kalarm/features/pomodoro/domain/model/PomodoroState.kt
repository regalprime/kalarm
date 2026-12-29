package com.king.kalarm.features.pomodoro.domain.model

import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

enum class PomodoroPhase { Focus, ShortBreak, LongBreak }

/** Cài đặt của người dùng. Khối init bảo đảm không bao giờ tồn tại một cài đặt sai. */
data class PomodoroSettings(
    val focusMinutes: Int = 25,
    val shortBreakMinutes: Int = 5,
    val longBreakMinutes: Int = 15,
    val sessionsBeforeLongBreak: Int = 4,
    val autoStartNext: Boolean = false,
) {
    init {
        require(focusMinutes in MINUTES_RANGE)
        require(shortBreakMinutes in MINUTES_RANGE)
        require(longBreakMinutes in MINUTES_RANGE)
        require(sessionsBeforeLongBreak in SESSIONS_RANGE)
    }

    fun durationOf(phase: PomodoroPhase): Duration = when (phase) {
        PomodoroPhase.Focus -> focusMinutes
        PomodoroPhase.ShortBreak -> shortBreakMinutes
        PomodoroPhase.LongBreak -> longBreakMinutes
    }.minutes

    // companion object chứa những thứ thuộc về lớp, không thuộc từng đối tượng (giống static).
    companion object {
        val MINUTES_RANGE = 1..180
        val SESSIONS_RANGE = 1..12
    }
}

/** Mỗi trạng thái chỉ mang đúng dữ liệu nó cần: Idle không thể có "giờ kết thúc". */
sealed interface TimerStatus {
    data object Idle : TimerStatus
    data class Running(val endsAt: Instant, val total: Duration) : TimerStatus
    data class Paused(val remaining: Duration, val total: Duration) : TimerStatus
}

/**
 * Máy trạng thái của Pomodoro. Bất biến: mỗi hành động trả về một trạng thái MỚI.
 *
 * Khi chạy, ta lưu MỐC KẾT THÚC chứ không giảm biến đếm mỗi giây. Dù app bị đóng 10 phút,
 * mở lại chỉ cần lấy endsAt - now là ra số đúng.
 */
data class PomodoroState(
    val phase: PomodoroPhase = PomodoroPhase.Focus,
    val timer: TimerStatus = TimerStatus.Idle,
    /** Số phiên tập trung đã xong trong chu kỳ hiện tại. */
    val completedFocus: Int = 0,
) {
    fun start(now: Instant, settings: PomodoroSettings): PomodoroState = when (timer) {
        TimerStatus.Idle -> {
            val total = settings.durationOf(phase)
            copy(timer = TimerStatus.Running(endsAt = now + total, total = total))
        }
        // Sau `is Paused`, Kotlin tự hiểu timer là Paused (smart cast), không cần ép kiểu.
        is TimerStatus.Paused ->
            copy(timer = TimerStatus.Running(endsAt = now + timer.remaining, total = timer.total))
        is TimerStatus.Running -> this
    }

    fun pause(now: Instant): PomodoroState =
        if (timer is TimerStatus.Running && timer.endsAt > now) {
            copy(timer = TimerStatus.Paused(remaining = timer.endsAt - now, total = timer.total))
        } else {
            this
        }

    fun reset(): PomodoroState = copy(timer = TimerStatus.Idle)

    fun isDue(now: Instant): Boolean = timer is TimerStatus.Running && timer.endsAt <= now

    /** Hết giờ: chuyển pha và tính phiên tập trung vừa xong. */
    fun complete(now: Instant, settings: PomodoroSettings): PomodoroState =
        advance(if (phase == PomodoroPhase.Focus) completedFocus + 1 else completedFocus, now, settings)

    /** Bỏ qua: chuyển pha nhưng KHÔNG tính là đã hoàn thành. */
    fun skip(now: Instant, settings: PomodoroSettings): PomodoroState =
        advance(completedFocus, now, settings)

    private fun advance(completed: Int, now: Instant, settings: PomodoroSettings): PomodoroState {
        val next = when (phase) {
            PomodoroPhase.Focus -> PomodoroState(
                phase = if (completed >= settings.sessionsBeforeLongBreak) {
                    PomodoroPhase.LongBreak
                } else {
                    PomodoroPhase.ShortBreak
                },
                completedFocus = completed,
            )
            PomodoroPhase.ShortBreak -> PomodoroState(completedFocus = completed)
            PomodoroPhase.LongBreak -> PomodoroState() // hết chu kỳ, đếm lại từ đầu
        }
        return if (settings.autoStartNext) next.start(now, settings) else next
    }
}
