package com.king.kalarm.di

import com.king.kalarm.core.data.createDatabase
import com.king.kalarm.core.data.createPreferences
import com.king.kalarm.features.alarm.domain.model.Alarm
import com.king.kalarm.features.alarm.domain.system.AlarmScheduler
import com.king.kalarm.features.pomodoro.domain.model.PomodoroPhase
import com.king.kalarm.features.pomodoro.domain.model.PomodoroState
import com.king.kalarm.features.pomodoro.domain.system.PomodoroReminder
import org.koin.dsl.module

val iosModule = module {
    single { createDatabase() }
    single { createPreferences() }
    single<AlarmScheduler> { UnsupportedAlarmScheduler() }
    single<PomodoroReminder> { SilentPomodoroReminder() }
}

// shortcut: iOS chưa có báo thức, màn hình sẽ hiện lời giải thích. Nâng cấp bằng AlarmKit (iOS 26+).
private class UnsupportedAlarmScheduler : AlarmScheduler {
    override val isSupported = false
    override fun schedule(alarm: Alarm) = Unit
    override fun cancel(id: Long) = Unit
}

// shortcut: iOS chỉ chuyển phiên khi app đang mở, không có thông báo. Nâng cấp bằng UNUserNotificationCenter.
private class SilentPomodoroReminder : PomodoroReminder {
    override fun update(state: PomodoroState) = Unit
    override fun notifyFinished(finished: PomodoroPhase, next: PomodoroPhase) = Unit
}
