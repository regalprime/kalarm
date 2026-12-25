package com.king.kalarm.di

import com.king.kalarm.alarm.data.RoomAlarmRepository
import com.king.kalarm.alarm.domain.AlarmRepository
import com.king.kalarm.alarm.domain.DeleteAlarm
import com.king.kalarm.alarm.domain.HandleAlarmFired
import com.king.kalarm.alarm.domain.RescheduleAlarms
import com.king.kalarm.alarm.domain.SaveAlarm
import com.king.kalarm.alarm.domain.SetAlarmEnabled
import com.king.kalarm.alarm.domain.SnoozeAlarm
import com.king.kalarm.alarm.presentation.AlarmViewModel
import com.king.kalarm.core.SystemTimeProvider
import com.king.kalarm.core.TimeProvider
import com.king.kalarm.core.data.AppDatabase
import com.king.kalarm.pomodoro.data.DefaultPomodoroRepository
import com.king.kalarm.pomodoro.domain.PomodoroController
import com.king.kalarm.pomodoro.domain.PomodoroRepository
import com.king.kalarm.pomodoro.presentation.PomodoroViewModel
import org.koin.core.context.startKoin
import org.koin.core.module.Module
import org.koin.core.module.dsl.factoryOf
import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.KoinAppDeclaration
import org.koin.dsl.bind
import org.koin.dsl.module

/**
 * "Bảng hướng dẫn lắp ráp" của app: muốn có X thì tạo thế nào.
 *
 * single: một đối tượng dùng chung. factory: mỗi lần xin là một đối tượng mới.
 * `singleOf(::Lớp) bind Interface::class`: ai xin Interface thì nhận Lớp đó.
 */
val sharedModule = module {
    singleOf(::SystemTimeProvider) bind TimeProvider::class

    single { get<AppDatabase>().alarmDao() }
    single { get<AppDatabase>().focusSessionDao() }
    singleOf(::RoomAlarmRepository) bind AlarmRepository::class
    singleOf(::DefaultPomodoroRepository) bind PomodoroRepository::class

    factoryOf(::SaveAlarm)
    factoryOf(::SetAlarmEnabled)
    factoryOf(::DeleteAlarm)
    factoryOf(::HandleAlarmFired)
    factoryOf(::SnoozeAlarm)
    factoryOf(::RescheduleAlarms)
    singleOf(::PomodoroController) // phải là single: khóa Mutex bên trong cần dùng chung

    viewModelOf(::AlarmViewModel)
    viewModelOf(::PomodoroViewModel)
}

/**
 * Mỗi nền tảng gọi hàm này một lần khi khởi động.
 * [platformModule] cung cấp phần riêng: database, DataStore, AlarmScheduler, PomodoroReminder.
 */
fun initKoin(platformModule: Module, configure: KoinAppDeclaration = {}) {
    startKoin {
        configure()
        modules(sharedModule, platformModule)
    }
}
