package com.king.kalarm.alarm

import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.king.kalarm.features.alarm.presentation.RingingScreen
import org.koin.android.ext.android.inject

/** Màn hình báo thức, hiện được trên màn hình khóa. */
class RingingActivity : ComponentActivity() {
    private val ringing: RingingState by inject()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        showOverLockScreen()
        setContent {
            val alarm by ringing.alarm.collectAsStateWithLifecycle()
            // Service đã dừng (tắt từ thông báo chẳng hạn) thì đóng màn hình.
            LaunchedEffect(alarm) { if (alarm == null) finish() }
            alarm?.let {
                RingingScreen(
                    label = it.label,
                    onDismiss = { send(AlarmRingService.ACTION_DISMISS) },
                    onSnooze = { send(AlarmRingService.ACTION_SNOOZE) },
                )
            }
        }
    }

    private fun send(action: String) {
        startService(AlarmRingService.serviceIntent(this, action))
    }

    private fun showOverLockScreen() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON,
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
}
