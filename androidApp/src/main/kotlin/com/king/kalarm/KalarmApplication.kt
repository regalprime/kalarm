package com.king.kalarm

import android.app.Application
import com.king.kalarm.alarm.AndroidAlarmScheduler
import com.king.kalarm.alarm.RingingState
import com.king.kalarm.core.data.createDatabase
import com.king.kalarm.core.data.createPreferences
import com.king.kalarm.di.initKoin
import com.king.kalarm.features.alarm.domain.system.AlarmScheduler
import com.king.kalarm.features.pomodoro.domain.system.PomodoroReminder
import com.king.kalarm.pomodoro.AndroidPomodoroReminder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module

/** Phần lắp ráp riêng của Android, bù vào chỗ trống mà sharedModule để lại. */
private val androidModule = module {
    single { createDatabase(androidContext()) }
    single { createPreferences(androidContext()) }
    singleOf(::AndroidAlarmScheduler) bind AlarmScheduler::class
    singleOf(::AndroidPomodoroReminder) bind PomodoroReminder::class
    singleOf(::RingingState)
    // Coroutine sống cùng app. SupervisorJob: một việc lỗi không kéo các việc khác hủy theo.
    single { CoroutineScope(SupervisorJob() + Dispatchers.Default) }
}

/** Android tạo lớp này trước mọi Activity, Service, Receiver, nên Koin luôn sẵn sàng. */
class KalarmApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        createNotificationChannels(this)
        initKoin(androidModule) { androidContext(this@KalarmApplication) }
    }
}
