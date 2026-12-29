package com.king.kalarm.core.data

import androidx.room.ConstructedBy
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.RoomDatabaseConstructor
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.king.kalarm.features.alarm.data.local.AlarmDao
import com.king.kalarm.features.alarm.data.local.AlarmEntity
import com.king.kalarm.features.pomodoro.data.local.FocusSessionDao
import com.king.kalarm.features.pomodoro.data.local.FocusSessionEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO

/** Khi đổi cấu trúc bảng: tăng version và viết migration, nếu không app sẽ crash khi cập nhật. */
@Database(entities = [AlarmEntity::class, FocusSessionEntity::class], version = 1)
@ConstructedBy(AppDatabaseConstructor::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun alarmDao(): AlarmDao
    abstract fun focusSessionDao(): FocusSessionDao
}

// expect = "mỗi nền tảng sẽ có bản riêng". Phần actual do Room (KSP) tự sinh.
@Suppress("KotlinNoActualForExpect")
expect object AppDatabaseConstructor : RoomDatabaseConstructor<AppDatabase> {
    override fun initialize(): AppDatabase
}

const val DATABASE_NAME = "kalarm.db"
const val PREFERENCES_NAME = "pomodoro.preferences_pb"

/** Mỗi nền tảng tạo builder (vì đường dẫn file khác nhau), phần cấu hình chung nằm ở đây. */
fun RoomDatabase.Builder<AppDatabase>.buildDatabase(): AppDatabase =
    setDriver(BundledSQLiteDriver())
        .setQueryCoroutineContext(Dispatchers.IO) // đọc/ghi file ở luồng nền
        .build()
