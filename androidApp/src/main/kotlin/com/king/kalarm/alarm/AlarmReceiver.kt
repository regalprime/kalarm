package com.king.kalarm.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat

/**
 * Hệ thống gọi vào đây đúng giờ hẹn, kể cả khi app đã đóng.
 *
 * Receiver chỉ sống vài giây nên không tự phát chuông được; nó giao việc cho Service.
 */
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getLongExtra(EXTRA_ALARM_ID, 0)
        ContextCompat.startForegroundService(context, AlarmRingService.ringIntent(context, id))
    }
}
