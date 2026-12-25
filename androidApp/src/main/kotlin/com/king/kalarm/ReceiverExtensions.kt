package com.king.kalarm

import android.content.BroadcastReceiver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Chạy hàm suspend trong BroadcastReceiver.
 *
 * Bình thường app có thể bị đóng ngay khi onReceive kết thúc. goAsync() xin thêm vài giây;
 * bắt buộc gọi finish() khi xong, nên đặt trong finally để lỗi cũng vẫn chạy tới.
 */
fun BroadcastReceiver.launchAsync(scope: CoroutineScope, block: suspend () -> Unit) {
    val pending = goAsync()
    scope.launch {
        try {
            block()
        } finally {
            pending.finish()
        }
    }
}
