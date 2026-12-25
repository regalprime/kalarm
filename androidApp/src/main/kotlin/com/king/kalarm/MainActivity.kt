package com.king.kalarm

import android.Manifest
import android.app.AlarmManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.getSystemService
import com.king.kalarm.alarm.RingingActivity
import com.king.kalarm.alarm.RingingState
import org.koin.android.ext.android.inject

class MainActivity : ComponentActivity() {

    // `by inject()`: Koin đưa đối tượng vào ở lần dùng đầu tiên.
    private val ringing: RingingState by inject()

    // Không xử lý kết quả: nếu bị từ chối, chuông vẫn kêu và mở app là thấy nút tắt.
    private val askNotifications =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // savedInstanceState khác null nghĩa là chỉ vừa xoay màn hình: đừng hỏi lại.
        if (savedInstanceState == null) requestPermissions()
        setContent { App() }
    }

    override fun onResume() {
        super.onResume()
        // Người dùng mở app trong lúc chuông kêu (ví dụ khi đã chặn thông báo).
        if (ringing.alarm.value != null) startActivity(Intent(this, RingingActivity::class.java))
    }

    private fun requestPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        val alarmManager = getSystemService<AlarmManager>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && alarmManager?.canUseExactAlarms() == false) {
            startActivity(
                Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:$packageName")),
            )
        }
    }
}
