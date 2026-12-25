package com.king.kalarm

import android.app.AlarmManager
import android.os.Build

/** Chỉ Android 12 (API 31, 32) cho người dùng thu hồi quyền này đối với app của ta. */
fun AlarmManager.canUseExactAlarms(): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.S || canScheduleExactAlarms()
