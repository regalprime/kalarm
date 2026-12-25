package com.king.kalarm.pomodoro

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.king.kalarm.launchAsync
import com.king.kalarm.features.pomodoro.domain.PomodoroController
import kotlinx.coroutines.CoroutineScope
import org.koin.core.component.KoinComponent
import org.koin.core.component.get

/** Hệ thống gọi khi hết giờ một phiên, kể cả lúc app đã đóng. */
class PomodoroReceiver : BroadcastReceiver(), KoinComponent {
    override fun onReceive(context: Context, intent: Intent) {
        launchAsync(get<CoroutineScope>()) { get<PomodoroController>().completeIfDue() }
    }
}
