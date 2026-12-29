package com.king.kalarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.king.kalarm.features.alarm.domain.usecase.RescheduleAlarms
import com.king.kalarm.features.pomodoro.domain.PomodoroController
import kotlinx.coroutines.CoroutineScope
import org.koin.core.component.KoinComponent
import org.koin.core.component.get

/**
 * Đặt lại mọi lịch hẹn sau khi khởi động lại máy, cập nhật app hoặc đổi múi giờ.
 *
 * Android tự tạo Receiver nên không truyền phụ thuộc qua constructor được;
 * KoinComponent cho phép lấy chúng bằng get().
 */
class RescheduleReceiver : BroadcastReceiver(), KoinComponent {
    override fun onReceive(context: Context, intent: Intent) {
        launchAsync(get<CoroutineScope>()) {
            get<RescheduleAlarms>()(zoneChanged = intent.action == Intent.ACTION_TIMEZONE_CHANGED)
            get<PomodoroController>().restore()
        }
    }
}
