# Bài 2: Kiến trúc của dự án

> Thư mục đã được chia lại (ui, domain, data). Đường dẫn trong bài này có thể là bản cũ; xem [cấu trúc hiện tại](../kien-truc-android.md#2-cấu-trúc-thư-mục).

Bản đầy đủ và mới nhất: [Kiến trúc của Kalarm](../kien-truc-android.md).

## Hai module

| Module | Chứa gì |
|---|---|
| `shared` | Nghiệp vụ, lưu trữ, giao diện. Chạy trên cả Android và iOS |
| `androidApp` | Những gì chỉ Android có: AlarmManager, Service, thông báo, quyền |

Trong `shared`, thư mục quyết định code chạy ở đâu: `commonMain` (mọi nơi), `androidMain`, `iosMain`.
Trong `commonMain` không import được `android.*`: trình biên dịch giữ kiến trúc sạch giúp bạn.

## Ba tầng (Clean Architecture)

```
presentation  ──►  domain  ◄──  data / androidApp
(màn hình,         (luật          (Room, DataStore,
 ViewModel)         nghiệp vụ)     AlarmManager)
```

**Quy tắc duy nhất cần nhớ: mũi tên luôn chỉ vào `domain`.** Domain không biết ai đang dùng nó.

- **domain** trả lời "app làm gì": *báo thức một lần reo xong thì tắt*, *đủ 4 phiên thì nghỉ dài*.
- **data** trả lời "lưu ở đâu, thế nào".
- **presentation** trả lời "hiện ra sao".

Code chia theo **tính năng** trước (`alarm/`, `pomodoro/`), theo tầng sau. Sửa báo thức thì chỉ mở thư mục `alarm/`.

## Domain cần đặt lịch, nhưng không được biết AlarmManager. Làm sao?

Domain khai báo một interface, tầng ngoài hiện thực:

```kotlin
// shared, domain: "tôi cần ai đó đặt lịch được"
interface AlarmScheduler { fun schedule(alarm: Alarm) }

// androidApp: "tôi làm được, bằng AlarmManager"
class AndroidAlarmScheduler(context: Context) : AlarmScheduler { ... }

// test: "tôi giả vờ làm, chỉ ghi vào Map"
class FakeScheduler : AlarmScheduler { ... }
```

Đây là **Dependency Inversion**. Lợi ích thấy ngay: test chạy không cần điện thoại, và iOS chỉ cần viết
thêm một lớp thay vì viết lại app.

## Dependency Injection (DI) và Koin

Lớp không tự tạo thứ nó cần mà **nhận qua constructor**:

```kotlin
class SaveAlarm(
    private val repository: AlarmRepository,
    private val scheduler: AlarmScheduler,
    private val time: TimeProvider,
)
```

Vậy ai tạo? Koin, theo bảng hướng dẫn trong
[AppModule.kt](../../shared/src/commonMain/kotlin/com/king/kalarm/di/AppModule.kt) và phần riêng của Android trong
[KalarmApplication.kt](../../androidApp/src/main/kotlin/com/king/kalarm/KalarmApplication.kt).
Dự án Android thuần thường dùng Hilt: cùng ý tưởng, nhưng Hilt không chạy trên iOS.

## Theo dấu một cú bấm "Lưu"

1. [AlarmEditorSheet](../../shared/src/commonMain/kotlin/com/king/kalarm/features/alarm/ui/component/AlarmEditorSheet.kt) tạo `AlarmSchedule.After(20.minutes)` và gọi `onSave`; màn hình gửi `AlarmEvent.Saved`.
2. [AlarmViewModel.onEvent](../../shared/src/commonMain/kotlin/com/king/kalarm/features/alarm/ui/AlarmViewModel.kt) mở coroutine, gọi use case.
3. [SaveAlarm](../../shared/src/commonMain/kotlin/com/king/kalarm/features/alarm/domain/usecase/SaveAlarm.kt) tính giờ reo, lưu, rồi đặt lịch.
4. [AlarmRepositoryImpl](../../shared/src/commonMain/kotlin/com/king/kalarm/features/alarm/data/repository/AlarmRepositoryImpl.kt) đổi `Alarm` thành `AlarmEntity` và ghi vào SQLite.
5. [AndroidAlarmScheduler](../../androidApp/src/main/kotlin/com/king/kalarm/alarm/AndroidAlarmScheduler.kt) gọi `AlarmManager`.
6. Room thấy bảng đổi, `observeAll()` phát danh sách mới, màn hình tự vẽ lại. **Không ai gọi "refresh".**

Hãy mở từng file theo thứ tự này một lần. Hiểu được luồng này là hiểu 80% dự án.

## Khi nào KHÔNG cần nhiều tầng?

App một màn hình, không lưu gì, thì một file là đủ. Tầng lớp có giá: nhiều file hơn. Nó đáng giá khi
logic đủ phức tạp để cần test, hoặc khi nhiều người cùng làm.

Trước: [Bài 1](01-kotlin-co-ban.md) · Tiếp theo: [Bài 3: Coroutine và Flow](03-coroutine-va-flow.md)

<!-- code-day-du -->
## Code đầy đủ và giải thích

Code dưới đây chép nguyên từ dự án ngày 2026-12-30. Mỗi file trả lời: What, When, Where, Why, How.

### `features/alarm/domain/repository/AlarmRepository.kt`

Đường dẫn: `shared/src/commonMain/kotlin/com/king/kalarm/features/alarm/domain/repository/AlarmRepository.kt`

- **What (là gì):** Interface: domain cần lưu và đọc báo thức.
- **When (khi nào):** Mọi lần đọc hoặc ghi báo thức.
- **Where (ở đâu):** Khai báo ở domain, cài đặt ở data.
- **Why (vì sao):** Dependency Inversion: đổi Room sang server không sửa use case; test dùng bản giả.
- **How (làm thế nào):** `Flow` cho danh sách tự cập nhật, `suspend` cho thao tác một lần.

```kotlin
package com.king.kalarm.features.alarm.domain.repository

import com.king.kalarm.features.alarm.domain.model.Alarm
import kotlinx.coroutines.flow.Flow

/*
 * Domain nói "tôi CẦN gì", còn tầng ngoài quyết định "làm BẰNG gì".
 * Đây là Dependency Inversion (chữ D trong SOLID): domain không biết Room hay Android tồn tại.
 */

/** Nơi lưu báo thức. Bản thật dùng Room, bản trong test dùng Map. */
interface AlarmRepository {
    /** Flow là dòng dữ liệu: mỗi khi database đổi, danh sách mới tự được phát ra. */
    fun observeAll(): Flow<List<Alarm>>

    /** `suspend`: hàm có thể tạm dừng để chờ mà không làm đứng luồng giao diện. */
    suspend fun get(id: Long): Alarm?

    /** Thêm mới nếu id = 0, ngược lại cập nhật. Trả về id thật. */
    suspend fun save(alarm: Alarm): Long
    suspend fun delete(id: Long)
}
```

### `features/alarm/domain/system/AlarmScheduler.kt`

Đường dẫn: `shared/src/commonMain/kotlin/com/king/kalarm/features/alarm/domain/system/AlarmScheduler.kt`

- **What (là gì):** Interface nhờ hệ điều hành đánh thức app.
- **When (khi nào):** Sau mỗi lần thay đổi giờ reo.
- **Where (ở đâu):** Domain khai báo; Android và iOS cài đặt riêng.
- **Why (vì sao):** Domain không được biết `AlarmManager`.
- **How (làm thế nào):** `isSupported` để UI báo rõ trên nền tảng chưa hỗ trợ.

```kotlin
package com.king.kalarm.features.alarm.domain.system

import com.king.kalarm.features.alarm.domain.model.Alarm

/** Nhờ hệ điều hành đánh thức app đúng giờ. */
interface AlarmScheduler {
    val isSupported: Boolean

    /** Đặt lịch theo alarm.triggerAt, thay thế lịch cũ có cùng id. */
    fun schedule(alarm: Alarm)
    fun cancel(id: Long)
}
```

### `features/alarm/data/repository/AlarmRepositoryImpl.kt`

Đường dẫn: `shared/src/commonMain/kotlin/com/king/kalarm/features/alarm/data/repository/AlarmRepositoryImpl.kt`

- **What (là gì):** Cài đặt `AlarmRepository` bằng Room.
- **When (khi nào):** Khi use case hoặc ViewModel gọi repository.
- **Where (ở đâu):** Tầng data, đăng ký trong Koin.
- **Why (vì sao):** Là chỗ duy nhất biết cả DAO lẫn model domain.
- **How (làm thế nào):** Ánh xạ bằng mapper. `upsert` trả -1 khi cập nhật nên giữ id cũ.

```kotlin
package com.king.kalarm.features.alarm.data.repository

import com.king.kalarm.features.alarm.data.local.AlarmDao
import com.king.kalarm.features.alarm.data.mapper.toDomain
import com.king.kalarm.features.alarm.data.mapper.toEntity
import com.king.kalarm.features.alarm.domain.model.Alarm
import com.king.kalarm.features.alarm.domain.repository.AlarmRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class AlarmRepositoryImpl(private val dao: AlarmDao) : AlarmRepository {

    // map ngoài biến đổi từng lần phát của Flow, map trong biến đổi từng phần tử của List.
    override fun observeAll(): Flow<List<Alarm>> =
        dao.observeAll().map { entities -> entities.map { it.toDomain() } }

    override suspend fun get(id: Long): Alarm? = dao.get(id)?.toDomain()

    override suspend fun save(alarm: Alarm): Long {
        val newId = dao.upsert(alarm.toEntity())
        // Khi cập nhật (không phải thêm mới), upsert trả về -1 nên giữ id cũ.
        return if (alarm.id == 0L) newId else alarm.id
    }

    override suspend fun delete(id: Long) = dao.delete(id)
}
```

### `features/alarm/domain/usecase/SaveAlarm.kt`

Đường dẫn: `shared/src/commonMain/kotlin/com/king/kalarm/features/alarm/domain/usecase/SaveAlarm.kt`

- **What (là gì):** Use case tạo hoặc sửa báo thức.
- **When (khi nào):** Người dùng bấm Lưu.
- **Where (ở đâu):** Domain; `AlarmViewModel` gọi.
- **Why (vì sao):** Quy tắc "lưu xong phải đặt lịch" nằm một chỗ, không rải trong UI.
- **How (làm thế nào):** Tính giờ reo, lưu để lấy id, rồi đặt lịch bằng id đó.

```kotlin
package com.king.kalarm.features.alarm.domain.usecase

import com.king.kalarm.core.TimeProvider
import com.king.kalarm.features.alarm.domain.model.Alarm
import com.king.kalarm.features.alarm.domain.model.AlarmSchedule
import com.king.kalarm.features.alarm.domain.model.nextTrigger
import com.king.kalarm.features.alarm.domain.repository.AlarmRepository
import com.king.kalarm.features.alarm.domain.system.AlarmScheduler

/** Tạo mới hoặc sửa báo thức, rồi bật nó lên. */
class SaveAlarm(
    private val repository: AlarmRepository,
    private val scheduler: AlarmScheduler,
    private val time: TimeProvider,
) {
    suspend operator fun invoke(id: Long, label: String, schedule: AlarmSchedule) {
        val alarm = Alarm(
            id = id,
            label = label.trim(),
            schedule = schedule,
            triggerAt = schedule.nextTrigger(time.now(), time.zone()),
        )
        // Phải lưu trước để có id, vì id là "tên" của lịch hẹn trong hệ điều hành.
        val savedId = repository.save(alarm)
        scheduler.schedule(alarm.copy(id = savedId))
    }
}
```

### `features/alarm/domain/usecase/SetAlarmEnabled.kt`

Đường dẫn: `shared/src/commonMain/kotlin/com/king/kalarm/features/alarm/domain/usecase/SetAlarmEnabled.kt`

- **What (là gì):** Use case bật hoặc tắt báo thức.
- **When (khi nào):** Người dùng gạt công tắc.
- **Where (ở đâu):** Domain; `AlarmViewModel` gọi.
- **Why (vì sao):** Bật/tắt phải đồng bộ cả database lẫn lịch hệ thống.
- **How (làm thế nào):** Bật thì tính giờ reo mới; tắt thì `triggerAt = null` và hủy lịch.

```kotlin
package com.king.kalarm.features.alarm.domain.usecase

import com.king.kalarm.core.TimeProvider
import com.king.kalarm.features.alarm.domain.model.Alarm
import com.king.kalarm.features.alarm.domain.model.nextTrigger
import com.king.kalarm.features.alarm.domain.repository.AlarmRepository
import com.king.kalarm.features.alarm.domain.system.AlarmScheduler

class SetAlarmEnabled(
    private val repository: AlarmRepository,
    private val scheduler: AlarmScheduler,
    private val time: TimeProvider,
) {
    suspend operator fun invoke(alarm: Alarm, enabled: Boolean) {
        // if/else trong Kotlin là biểu thức, trả về được giá trị.
        val triggerAt = if (enabled) alarm.schedule.nextTrigger(time.now(), time.zone()) else null
        val updated = alarm.copy(triggerAt = triggerAt)
        repository.save(updated)
        if (enabled) scheduler.schedule(updated) else scheduler.cancel(alarm.id)
    }
}
```

### `features/alarm/domain/usecase/DeleteAlarm.kt`

Đường dẫn: `shared/src/commonMain/kotlin/com/king/kalarm/features/alarm/domain/usecase/DeleteAlarm.kt`

- **What (là gì):** Use case xóa báo thức.
- **When (khi nào):** Người dùng bấm nút xóa.
- **Where (ở đâu):** Domain.
- **Why (vì sao):** Xóa mà quên hủy lịch thì chuông vẫn reo.
- **How (làm thế nào):** Hủy lịch trước, xóa sau: nếu dừng giữa chừng thì còn dòng để xóa lại, không còn lịch mồ côi.

```kotlin
package com.king.kalarm.features.alarm.domain.usecase

import com.king.kalarm.features.alarm.domain.repository.AlarmRepository
import com.king.kalarm.features.alarm.domain.system.AlarmScheduler

class DeleteAlarm(
    private val repository: AlarmRepository,
    private val scheduler: AlarmScheduler,
) {
    suspend operator fun invoke(id: Long) {
        scheduler.cancel(id)
        repository.delete(id)
    }
}
```

### `di/AppModule.kt`

Đường dẫn: `shared/src/commonMain/kotlin/com/king/kalarm/di/AppModule.kt`

- **What (là gì):** Bảng lắp ráp phụ thuộc (Koin).
- **When (khi nào):** Một lần lúc app khởi động.
- **Where (ở đâu):** `shared`; Android và iOS thêm module riêng.
- **Why (vì sao):** Lớp chỉ khai báo thứ nó cần, không tự tạo, nên thay được khi test.
- **How (làm thế nào):** `single` dùng chung, `factory` tạo mới, `viewModelOf` theo vòng đời ViewModel.

```kotlin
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
```

## Nâng lên chuẩn enterprise

**Kết quả lỗi là một kiểu, không phải exception trôi nổi.** *What:* `Outcome` gói thành công hoặc lỗi. *When:* thao tác có thể thất bại (database đầy, mạng). *Where:* `core`. *Why:* nơi gọi buộc phải xử lý. *How:* `CancellationException` phải ném tiếp, nếu không coroutine không hủy được.

`shared/src/commonMain/kotlin/com/king/kalarm/core/Outcome.kt`

```kotlin
package com.king.kalarm.core

import kotlin.coroutines.cancellation.CancellationException

sealed interface Outcome<out T> {
    data class Success<T>(val value: T) : Outcome<T>
    data class Failure(val cause: Exception) : Outcome<Nothing>
}

/** Chạy [block] và đổi exception thành [Outcome.Failure]. */
suspend fun <T> outcomeOf(block: suspend () -> T): Outcome<T> =
    try {
        Outcome.Success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Outcome.Failure(e)
    }
```
