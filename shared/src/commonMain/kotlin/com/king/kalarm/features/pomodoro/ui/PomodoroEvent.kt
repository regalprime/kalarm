package com.king.kalarm.features.pomodoro.ui

import com.king.kalarm.features.pomodoro.domain.model.PomodoroSettings

/** Những việc người dùng làm trên màn hình Pomodoro. */
sealed interface PomodoroEvent {
    data object StartPauseClicked : PomodoroEvent
    data object ResetClicked : PomodoroEvent
    data object SkipClicked : PomodoroEvent
    data class SettingsSaved(val settings: PomodoroSettings) : PomodoroEvent
}
