# Domain của báo thức và cách gọi API

Đường dẫn ngắn `features/...`, `core/...`, `di/...` là trong `shared/src/commonMain/kotlin/com/king/kalarm/`.

## 1. Vì sao `Alarm` là `data class`?

`data class` dành cho thứ **chỉ để chứa dữ liệu**. Kotlin tự viết sẵn cho bạn:

| Được tặng | App dùng để làm gì |
|---|---|
| `equals` so sánh theo nội dung | `StateFlow` thấy state không đổi thì không vẽ lại |
| `copy(...)` | "sửa" bằng cách tạo bản mới: `alarm.copy(triggerAt = null)` |
| `toString` | in ra log đọc được |
| `hashCode` | dùng làm khóa trong `Set`, `Map` |

```kotlin
val off = alarm.copy(triggerAt = null)   // alarm cũ không đổi
```

Vì sao không sửa thẳng? Mọi thuộc tính là `val`. Compose và Flow phát hiện thay đổi bằng cách so **đối tượng cũ với mới**.
Sửa tại chỗ thì cũ và mới là một, màn hình không cập nhật.

Với class thường, hai báo thức giống hệt nhau vẫn bị coi là khác nhau.

Bên Flutter, bạn đạt được điều này bằng `freezed` hoặc `Equatable` + `copyWith`.

**Khi nào không dùng `data class`?** Class có hành vi và phụ thuộc, như `SaveAlarm` hay ViewModel:
so sánh hay sao chép chúng không có nghĩa.

Trong cùng file còn có `sealed interface AlarmSchedule`: báo thức là **một trong hai** kiểu (`After` hoặc `At`).
Quên xử lý một kiểu trong `when` là không build được.

## 2. Model và repository: file nào làm gì?

| File | Là gì | Trả lời | Flutter |
|---|---|---|---|
| `domain/model/Alarm.kt` | entity | báo thức *là gì* | `entity` |
| `domain/model/AlarmSchedule.kt` | hai kiểu hẹn giờ và hàm `nextTrigger` | *khi nào* reo | `entity` |
| `domain/repository/AlarmRepository.kt` | interface **repository** | lưu, đọc báo thức | `abstract class Repository` |
| `domain/system/AlarmScheduler.kt` | interface tới hệ điều hành, **không phải** repository | nhờ máy reo đúng giờ | |
| `domain/usecase/*.kt` | use case | app *làm gì* | `usecase` |

```
domain/repository/AlarmRepository          domain/system/AlarmScheduler
              ▲ implement                              ▲ implement
data/repository/AlarmRepositoryImpl        androidApp/AndroidAlarmScheduler
```

## 3. Bấm nút gửi dữ liệu lên server

Ví dụ: nút **Sao lưu** gửi danh sách báo thức bằng `POST /alarms/backup`.

> Phần này **chưa được thêm vào dự án**. Code đã build và chạy test trên bản sao (Android, iOS compile),
> (trước khi chia lại thư mục; `package` và `import` bên dưới đã đổi theo nhưng chưa build lại), chưa gọi server thật và chưa bấm thử trên máy. `api.example.com` là địa chỉ giả: đổi thành server của bạn.

### 3.1 Luồng

```
Nút "Sao lưu"
  → AlarmEvent.BackupClicked
  → AlarmViewModel             state: Sending
  → BackupAlarms (use case)    đọc báo thức từ AlarmRepository
  → AlarmBackupRepository      interface, ở domain
  ← KtorAlarmBackupRepository  data/repository: đổi sang DTO, POST
  → BackupResult               Success | NoNetwork | ServerError
  → state: Done(result)        nút đổi chữ
```

Các quyết định và lý do:

| Quyết định | Lý do |
|---|---|
| Dùng **Ktor** | chạy cả Android và iOS. Retrofit phổ biến ở app thuần Android nhưng không chạy trên iOS |
| Interface **riêng** cho server, không nhét vào `AlarmRepository` | hai việc khác nhau, test và thay đổi độc lập |
| **DTO** tách khỏi `Alarm` | server đổi JSON thì domain không đổi |
| Trả `BackupResult`, không ném exception ra ngoài | ViewModel buộc phải xử lý đủ các trường hợp |
| Trạng thái `Sending` | khóa nút, tránh gửi hai lần |

`suspend` + coroutine nghĩa là chờ mạng mà màn hình không đơ, giống `async/await`.

### 3.2 Thư viện

`gradle/libs.versions.toml`:

```toml
# [versions]
ktor = "3.6.3"

# [libraries]
ktor-client-core = { module = "io.ktor:ktor-client-core", version.ref = "ktor" }
ktor-client-content-negotiation = { module = "io.ktor:ktor-client-content-negotiation", version.ref = "ktor" }
ktor-serialization-kotlinx-json = { module = "io.ktor:ktor-serialization-kotlinx-json", version.ref = "ktor" }
ktor-client-okhttp = { module = "io.ktor:ktor-client-okhttp", version.ref = "ktor" }
ktor-client-darwin = { module = "io.ktor:ktor-client-darwin", version.ref = "ktor" }
ktor-client-mock = { module = "io.ktor:ktor-client-mock", version.ref = "ktor" }

# [plugins]
kotlinSerialization = { id = "org.jetbrains.kotlin.plugin.serialization", version.ref = "kotlin" }
```

`build.gradle.kts` ở gốc, trong `plugins`:

```kotlin
alias(libs.plugins.kotlinSerialization) apply false
```

`shared/build.gradle.kts`:

```kotlin
// trong plugins
alias(libs.plugins.kotlinSerialization)

// trong sourceSets
androidMain.dependencies { implementation(libs.ktor.client.okhttp) }
iosMain.dependencies { implementation(libs.ktor.client.darwin) }
commonMain.dependencies {
    implementation(libs.ktor.client.core)
    implementation(libs.ktor.client.content.negotiation)
    implementation(libs.ktor.serialization.kotlinx.json)
}
commonTest.dependencies { implementation(libs.ktor.client.mock) }
```

(Thêm các dòng vào khối đã có, đừng tạo khối trùng.) `androidApp/src/main/AndroidManifest.xml`:

```xml
<uses-permission android:name="android.permission.INTERNET" />
```

Bấm **Sync Now** sau khi sửa Gradle.

### 3.3 File mới

`features/alarm/domain/model/BackupResult.kt`

```kotlin
package com.king.kalarm.features.alarm.domain.model

/** Kết quả gửi lên server, viết bằng ngôn ngữ của app (không lộ chuyện HTTP ra ngoài). */
sealed interface BackupResult {
    data object Success : BackupResult
    data object NoNetwork : BackupResult
    data class ServerError(val code: Int) : BackupResult
}
```

`features/alarm/domain/repository/AlarmBackupRepository.kt`

```kotlin
package com.king.kalarm.features.alarm.domain.repository

import com.king.kalarm.features.alarm.domain.model.Alarm
import com.king.kalarm.features.alarm.domain.model.BackupResult

/** Domain chỉ nói "tôi cần gửi được danh sách báo thức đi đâu đó". */
interface AlarmBackupRepository {
    suspend fun upload(alarms: List<Alarm>): BackupResult
}
```

`features/alarm/domain/usecase/BackupAlarms.kt`

```kotlin
package com.king.kalarm.features.alarm.domain.usecase

import com.king.kalarm.features.alarm.domain.model.BackupResult
import com.king.kalarm.features.alarm.domain.repository.AlarmBackupRepository
import com.king.kalarm.features.alarm.domain.repository.AlarmRepository
import kotlinx.coroutines.flow.first

class BackupAlarms(
    private val alarms: AlarmRepository,
    private val backup: AlarmBackupRepository,
) {
    suspend operator fun invoke(): BackupResult = backup.upload(alarms.observeAll().first())
}
```

`features/alarm/data/remote/AlarmDto.kt`

```kotlin
package com.king.kalarm.features.alarm.data.remote

import com.king.kalarm.features.alarm.domain.model.Alarm
import com.king.kalarm.features.alarm.domain.model.AlarmSchedule
import kotlinx.serialization.Serializable

/** Hình dạng JSON mà server nhận. Đổi API thì chỉ sửa ở đây. */
@Serializable
data class AlarmBackupRequest(val alarms: List<AlarmDto>)

@Serializable
data class AlarmDto(
    val id: Long,
    val label: String,
    val enabled: Boolean,
    val afterMinutes: Long? = null,
    val time: String? = null,
    val repeatDays: List<String> = emptyList(),
)

fun Alarm.toDto(): AlarmDto = when (val s = schedule) {
    is AlarmSchedule.After -> AlarmDto(id, label, isEnabled, afterMinutes = s.duration.inWholeMinutes)
    is AlarmSchedule.At ->
        AlarmDto(id, label, isEnabled, time = s.time.toString(), repeatDays = s.repeatDays.map { it.name })
}
```

`features/alarm/data/repository/KtorAlarmBackupRepository.kt`

```kotlin
package com.king.kalarm.features.alarm.data.repository

import com.king.kalarm.features.alarm.data.remote.AlarmBackupRequest
import com.king.kalarm.features.alarm.data.remote.toDto
import com.king.kalarm.features.alarm.domain.model.Alarm
import com.king.kalarm.features.alarm.domain.model.BackupResult
import com.king.kalarm.features.alarm.domain.repository.AlarmBackupRepository
import io.ktor.client.HttpClient
import io.ktor.client.plugins.ResponseException
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.io.IOException

class KtorAlarmBackupRepository(private val client: HttpClient) : AlarmBackupRepository {

    override suspend fun upload(alarms: List<Alarm>): BackupResult =
        try {
            client.post("alarms/backup") {
                contentType(ContentType.Application.Json)
                setBody(AlarmBackupRequest(alarms.map { it.toDto() }))
            }
            BackupResult.Success
        } catch (e: ResponseException) { // server trả 4xx, 5xx
            BackupResult.ServerError(e.response.status.value)
        } catch (e: IOException) { // mất mạng, quá giờ chờ
            BackupResult.NoNetwork
        }
    // Không bắt Exception chung chung: nó nuốt luôn lệnh hủy coroutine.
}
```

`core/network/HttpClientDefaults.kt`

```kotlin
package com.king.kalarm.core.network

import io.ktor.client.HttpClientConfig
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.serialization.kotlinx.json.json

// Đổi thành địa chỉ server thật. Dấu / ở cuối là bắt buộc.
private const val BASE_URL = "https://api.example.com/v1/"

/** Cấu hình chung cho mọi lời gọi API. */
fun HttpClientConfig<*>.kalarmDefaults() {
    expectSuccess = true // mã 4xx, 5xx thành exception
    install(ContentNegotiation) { json() }
    install(HttpTimeout) { requestTimeoutMillis = 15_000 }
    defaultRequest { url(BASE_URL) }
}
```

### 3.4 Đăng ký Koin (`di/AppModule.kt`)

```kotlin
import com.king.kalarm.core.network.kalarmDefaults
import com.king.kalarm.features.alarm.data.repository.KtorAlarmBackupRepository
import com.king.kalarm.features.alarm.domain.repository.AlarmBackupRepository
import com.king.kalarm.features.alarm.domain.usecase.BackupAlarms
import io.ktor.client.HttpClient

// trong sharedModule
single { HttpClient { kalarmDefaults() } }   // một client cho cả app
singleOf(::KtorAlarmBackupRepository) bind AlarmBackupRepository::class
factoryOf(::BackupAlarms)
```

### 3.5 Tầng UI (sửa file có sẵn trong `features/alarm/ui`, thư mục `ui`)

`AlarmUiState.kt`: thêm vào cuối `AlarmUiState` và bên dưới nó (import `...alarm.domain.model.BackupResult`):

```kotlin
    val backup: BackupStatus = BackupStatus.Idle,
)

sealed interface BackupStatus {
    data object Idle : BackupStatus
    data object Sending : BackupStatus
    data class Done(val result: BackupResult) : BackupStatus
}
```

`AlarmEvent.kt`: thêm trong `sealed interface`:

```kotlin
    data object BackupClicked : AlarmEvent
```

`AlarmViewModel.kt` (import `BackupAlarms`, `MutableStateFlow`):

```kotlin
// thêm tham số constructor
    private val backupAlarms: BackupAlarms,

// thêm trước `val state`
    private val backup = MutableStateFlow<BackupStatus>(BackupStatus.Idle)

// sửa dòng combine, thêm `backup = backupStatus` vào AlarmUiState(...)
    val state: StateFlow<AlarmUiState> = combine(repository.observeAll(), ticks, backup) { alarms, _, backupStatus ->

// thêm hàm
    private fun sendBackup() {
        if (backup.value == BackupStatus.Sending) return // chặn bấm hai lần
        backup.value = BackupStatus.Sending
        viewModelScope.launch { backup.value = BackupStatus.Done(backupAlarms()) }
    }

// thêm nhánh trong `when (event)`
                AlarmEvent.BackupClicked -> sendBackup()
```

`AlarmScreen.kt` (import `androidx.compose.material3.Button`, `...alarm.domain.model.BackupResult`).
Trong `AlarmContent`, ngay trước `if (state.isSupported)`:

```kotlin
        BackupButton(
            status = state.backup,
            onClick = { onEvent(AlarmEvent.BackupClicked) },
            modifier = Modifier.align(Alignment.BottomStart).padding(16.dp),
        )
```

Thêm hàm:

```kotlin
@Composable
private fun BackupButton(status: BackupStatus, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val text = when (status) {
        BackupStatus.Idle -> "Sao lưu"
        BackupStatus.Sending -> "Đang gửi..."
        is BackupStatus.Done -> when (val result = status.result) {
            BackupResult.Success -> "Đã sao lưu"
            BackupResult.NoNetwork -> "Mất mạng, thử lại"
            is BackupResult.ServerError -> "Lỗi ${result.code}, thử lại"
        }
    }
    Button(onClick = onClick, enabled = status != BackupStatus.Sending, modifier = modifier) { Text(text) }
}
```

Chữ viết thẳng trong code cho ngắn; làm thật thì chuyển vào `strings.xml`.

### 3.6 Test không cần server

`shared/src/commonTest/kotlin/com/king/kalarm/alarm/KtorAlarmBackupRepositoryTest.kt`

```kotlin
package com.king.kalarm.alarm

import com.king.kalarm.core.network.kalarmDefaults
import com.king.kalarm.features.alarm.data.repository.KtorAlarmBackupRepository
import com.king.kalarm.features.alarm.domain.model.BackupResult
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException

class KtorAlarmBackupRepositoryTest {
    private fun repository(engine: MockEngine) =
        KtorAlarmBackupRepository(HttpClient(engine) { kalarmDefaults() })

    @Test
    fun `server tra 200`() = runTest {
        val result = repository(MockEngine { respond("") }).upload(emptyList())
        assertEquals(BackupResult.Success, result)
    }

    @Test
    fun `server tra 500`() = runTest {
        val engine = MockEngine { respond("", HttpStatusCode.InternalServerError) }
        assertEquals(BackupResult.ServerError(500), repository(engine).upload(emptyList()))
    }

    @Test
    fun `mat mang`() = runTest {
        val engine = MockEngine { throw IOException("offline") }
        assertEquals(BackupResult.NoNetwork, repository(engine).upload(emptyList()))
    }
}
```

```bash
./gradlew :shared:testAndroidHostTest
```

## 4. Ra sản phẩm thật còn cần

Chỉ thêm khi có nhu cầu:

- **Đăng nhập:** gửi token bằng plugin `Auth` của Ktor, lưu token ở nơi được mã hóa. Không viết API key hay mật khẩu vào code, nhất là repo công khai.
- **Gửi lại khi mất mạng, kể cả khi đã đóng app:** `WorkManager` (Android). Cách ở trên dừng nếu app bị đóng giữa chừng.
- **Nhiều môi trường:** địa chỉ server riêng cho dev và production, thay cho hằng `BASE_URL`.
- **Server nhận trùng:** server nên coi gửi lại cùng dữ liệu là một lần.

Đọc thêm: [kiến trúc của Kalarm](kien-truc-android.md)

<!-- code-day-du -->
## Giải thích 5W1H cho các file ở mục 3

Code mục 3 vẫn **chưa được thêm vào dự án** và chưa build lại sau khi chia thư mục.

| File / khối | What | When | Where | Why | How |
|---|---|---|---|---|---|
| `BackupResult` | kết quả gửi | sau khi gọi server | domain/model | không lộ HTTP ra ngoài | `sealed interface` |
| `AlarmBackupRepository` | hợp đồng gửi dữ liệu | use case gọi | domain/repository | đổi server không sửa domain | `suspend fun upload` |
| `BackupAlarms` | use case sao lưu | bấm nút | domain/usecase | gom "đọc rồi gửi" | `observeAll().first()` |
| `AlarmDto` | hình dạng JSON | khi gửi | data/remote | API đổi chỉ sửa ở đây | `@Serializable`, `toDto()` |
| `KtorAlarmBackupRepository` | gọi HTTP | khi upload | data/repository | đổi exception thành kết quả | bắt `ResponseException`, `IOException` |
| `kalarmDefaults` | cấu hình client | tạo `HttpClient` | core/network | timeout và base URL một chỗ | `expectSuccess`, `HttpTimeout` |
| `KtorAlarmBackupRepositoryTest` | test không cần server | CI | commonTest | kiểm cả nhánh lỗi | `MockEngine` |
