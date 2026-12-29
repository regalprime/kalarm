package com.king.kalarm.di

import com.king.kalarm.core.SystemTimeProvider
import com.king.kalarm.core.TimeProvider
import com.king.kalarm.core.data.AppDatabase
import com.king.kalarm.features.alarm.data.repository.AlarmRepositoryImpl
import com.king.kalarm.features.alarm.domain.repository.AlarmRepository
import com.king.kalarm.features.alarm.domain.usecase.DeleteAlarm
import com.king.kalarm.features.alarm.domain.usecase.HandleAlarmFired
import com.king.kalarm.features.alarm.domain.usecase.RescheduleAlarms
import com.king.kalarm.features.alarm.domain.usecase.SaveAlarm
import com.king.kalarm.features.alarm.domain.usecase.SetAlarmEnabled
import com.king.kalarm.features.alarm.domain.usecase.SnoozeAlarm
import com.king.kalarm.features.alarm.ui.AlarmViewModel
import com.king.kalarm.features.focus_tracking.ui.FocusTrackingViewModel
import com.king.kalarm.features.pomodoro.data.repository.PomodoroRepositoryImpl
import com.king.kalarm.features.pomodoro.domain.PomodoroController
import com.king.kalarm.features.pomodoro.domain.repository.PomodoroRepository
import com.king.kalarm.features.pomodoro.ui.PomodoroViewModel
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
    singleOf(::AlarmRepositoryImpl) bind AlarmRepository::class
    singleOf(::PomodoroRepositoryImpl) bind PomodoroRepository::class

    factoryOf(::SaveAlarm)
    factoryOf(::SetAlarmEnabled)
    factoryOf(::DeleteAlarm)
    factoryOf(::HandleAlarmFired)
    factoryOf(::SnoozeAlarm)
    factoryOf(::RescheduleAlarms)
    singleOf(::PomodoroController) // phải là single: khóa Mutex bên trong cần dùng chung

    viewModelOf(::AlarmViewModel)
    viewModelOf(::PomodoroViewModel)
    viewModelOf(::FocusTrackingViewModel)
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
