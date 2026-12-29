package com.king.kalarm.features.pomodoro.data.local

import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.king.kalarm.features.pomodoro.domain.model.PomodoroPhase
import com.king.kalarm.features.pomodoro.domain.model.PomodoroSettings
import com.king.kalarm.features.pomodoro.domain.model.PomodoroState
import com.king.kalarm.features.pomodoro.domain.model.TimerStatus
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant

/*
 * DataStore lưu dạng khóa - giá trị. File này đổi trạng thái qua lại dạng đó.
 *
 * Trạng thái đồng hồ: có ENDS_AT là đang chạy, có REMAINING là tạm dừng, không có gì là chờ.
 */

private val FOCUS = intPreferencesKey("focus_minutes")
private val SHORT_BREAK = intPreferencesKey("short_break_minutes")
private val LONG_BREAK = intPreferencesKey("long_break_minutes")
private val SESSIONS = intPreferencesKey("sessions_before_long_break")
private val AUTO_START = booleanPreferencesKey("auto_start_next")

private val PHASE = stringPreferencesKey("phase")
private val COMPLETED = intPreferencesKey("completed_focus")
private val ENDS_AT = longPreferencesKey("ends_at_millis")
private val REMAINING = longPreferencesKey("remaining_millis")
private val TOTAL = longPreferencesKey("total_millis")

fun Preferences.toSettings(): PomodoroSettings {
    val defaults = PomodoroSettings()
    return PomodoroSettings(
        focusMinutes = this[FOCUS] ?: defaults.focusMinutes,
        shortBreakMinutes = this[SHORT_BREAK] ?: defaults.shortBreakMinutes,
        longBreakMinutes = this[LONG_BREAK] ?: defaults.longBreakMinutes,
        sessionsBeforeLongBreak = this[SESSIONS] ?: defaults.sessionsBeforeLongBreak,
        autoStartNext = this[AUTO_START] ?: defaults.autoStartNext,
    )
}

fun MutablePreferences.write(settings: PomodoroSettings) {
    this[FOCUS] = settings.focusMinutes
    this[SHORT_BREAK] = settings.shortBreakMinutes
    this[LONG_BREAK] = settings.longBreakMinutes
    this[SESSIONS] = settings.sessionsBeforeLongBreak
    this[AUTO_START] = settings.autoStartNext
}

fun Preferences.toState(): PomodoroState {
    val endsAt = this[ENDS_AT]
    val remaining = this[REMAINING]
    val total = (this[TOTAL] ?: 0).milliseconds
    return PomodoroState(
        phase = this[PHASE]?.let(PomodoroPhase::valueOf) ?: PomodoroPhase.Focus,
        timer = when {
            endsAt != null -> TimerStatus.Running(Instant.fromEpochMilliseconds(endsAt), total)
            remaining != null -> TimerStatus.Paused(remaining.milliseconds, total)
            else -> TimerStatus.Idle
        },
        completedFocus = this[COMPLETED] ?: 0,
    )
}

fun MutablePreferences.write(state: PomodoroState) {
    this[PHASE] = state.phase.name
    this[COMPLETED] = state.completedFocus
    remove(ENDS_AT)
    remove(REMAINING)
    remove(TOTAL)
    when (val timer = state.timer) {
        TimerStatus.Idle -> Unit // Unit = "không có gì đáng trả về", giống void
        is TimerStatus.Running -> {
            this[ENDS_AT] = timer.endsAt.toEpochMilliseconds()
            this[TOTAL] = timer.total.inWholeMilliseconds
        }
        is TimerStatus.Paused -> {
            this[REMAINING] = timer.remaining.inWholeMilliseconds
            this[TOTAL] = timer.total.inWholeMilliseconds
        }
    }
}
