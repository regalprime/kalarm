# Đăng ký, đăng nhập, lấy thông tin người dùng (server giả Ktor)

Làm theo thứ tự. Code chỉ build được sau khi xong **bước 1 đến 6**. Bản thiết kế: `docs/superpowers/specs/2026-12-30-dang-nhap-design.md`.

## 0. Bức tranh chung

```
AuthScreen ──▶ AuthViewModel ──▶ AuthRepository (domain: interface)
                                        ▲
                                 AuthRepositoryImpl ──▶ HttpClient ──▶ MockEngine (server giả)
                                        │
                                    TokenStore ──▶ DataStore (mã hóa bằng Keystore)
```

| Flutter | Ở đây |
|---|---|
| `dio` / `http` | Ktor `HttpClient` |
| dio interceptor làm mới token | plugin `Auth` của Ktor |
| `http_mock_adapter` | `MockEngine` |
| `json_serializable` | `@Serializable` |
| `flutter_secure_storage` | Keystore + DataStore |
| `StreamBuilder` trên auth state | `session: StateFlow` + `when` |
| `TextFormField` | `OutlinedTextField` |

**Kiến thức nền**
- **Đăng nhập** là đổi email + mật khẩu lấy token. Sau đó app gửi token, không gửi lại mật khẩu, và không bao giờ lưu mật khẩu.
- **Access token** sống ngắn, gửi kèm mọi yêu cầu. **Refresh token** sống dài, chỉ dùng để xin access token mới.
- **401** là "chưa xác thực", **409** là "trùng" (email đã dùng).
- **Domain không biết mạng.** UI chỉ thấy `AuthRepository`, nên đổi server không phải sửa UI.

## 1. Thư viện

`MockEngine` thay phần gửi gói tin, còn mọi thứ khác (JSON, header, mã lỗi) chạy thật. `kotlinSerialization` là plugin biên dịch, sinh code đọc và ghi JSON cho lớp `@Serializable`.

`gradle/libs.versions.toml`
```diff
@@
 androidx-testRunner = "1.7.0"
 composeMultiplatform = "1.13.0"
 kotlin = "2.4.21"
+ktor = "3.6.3"
 material3 = "1.13.0"
 coroutines = "1.11.0"
 datastore = "1.3.0"
@@
 androidx-room-compiler = { module = "androidx.room:room-compiler", version.ref = "room" }
 androidx-sqlite-bundled = { module = "androidx.sqlite:sqlite-bundled", version.ref = "sqlite" }
 
+ktor-client-core = { module = "io.ktor:ktor-client-core", version.ref = "ktor" }
+ktor-client-content-negotiation = { module = "io.ktor:ktor-client-content-negotiation", version.ref = "ktor" }
+ktor-client-auth = { module = "io.ktor:ktor-client-auth", version.ref = "ktor" }
+ktor-client-mock = { module = "io.ktor:ktor-client-mock", version.ref = "ktor" }
+ktor-serialization-json = { module = "io.ktor:ktor-serialization-kotlinx-json", version.ref = "ktor" }
+
 [plugins]
+kotlinSerialization = { id = "org.jetbrains.kotlin.plugin.serialization", version.ref = "kotlin" }
 androidApplication = { id = "com.android.application", version.ref = "agp" }
 androidMultiplatformLibrary = { id = "com.android.kotlin.multiplatform.library", version.ref = "agp" }
 composeMultiplatform = { id = "org.jetbrains.compose", version.ref = "composeMultiplatform" }
```

`build.gradle.kts`
```diff
@@
     alias(libs.plugins.composeCompiler) apply false
     alias(libs.plugins.kotlinMultiplatform) apply false
     alias(libs.plugins.ksp) apply false
+    alias(libs.plugins.kotlinSerialization) apply false
     alias(libs.plugins.room) apply false
 }
```

`shared/build.gradle.kts`
```diff
@@
     alias(libs.plugins.composeCompiler)
     alias(libs.plugins.ksp)
     alias(libs.plugins.room)
+    alias(libs.plugins.kotlinSerialization)
 }
 
 kotlin {
@@
             api(libs.androidx.room.runtime)
             implementation(libs.androidx.sqlite.bundled)
             implementation(compose.materialIconsExtended)
+            implementation(libs.ktor.client.core)
+            implementation(libs.ktor.client.content.negotiation)
+            implementation(libs.ktor.client.auth)
+            implementation(libs.ktor.serialization.json)
+            // Server giả. Bỏ dòng này khi đã có back end.
+            implementation(libs.ktor.client.mock)
         }
         commonTest.dependencies {
             implementation(libs.kotlin.test)
```

Sau đó **Sync Gradle**.

## 2. Domain: app cần gì

- `SessionState` là `sealed interface`: chỉ có bốn khả năng, và `when` bắt bạn xử lý đủ cả bốn.
- `Unavailable` tách "mất mạng" khỏi "hết phiên". Gộp lại thì người dùng bị đăng xuất mỗi lần rớt mạng.
- Lỗi trả về là `enum`, không phải câu chữ. UI quyết định hiển thị gì.

`shared/src/commonMain/kotlin/com/king/kalarm/features/auth/domain/AuthRepository.kt`
```kotlin
package com.king.kalarm.features.auth.domain

import kotlinx.coroutines.flow.StateFlow

data class User(val id: String, val name: String, val email: String)

sealed interface SessionState {
    data object Loading : SessionState
    data object LoggedOut : SessionState
    /** Còn token nhưng chưa lấy được thông tin (mất mạng, server lỗi). Không đăng xuất. */
    data object Unavailable : SessionState
    data class LoggedIn(val user: User) : SessionState
}

enum class AuthError { InvalidCredentials, EmailTaken, Network, Unknown }

/** Hàm trả về null nghĩa là thành công. */
interface AuthRepository {
    val session: StateFlow<SessionState>
    suspend fun restore()
    suspend fun login(email: String, password: String): AuthError?
    suspend fun register(name: String, email: String, password: String): AuthError?
    suspend fun logout()
}
```

`shared/src/commonMain/kotlin/com/king/kalarm/features/auth/domain/AuthValidation.kt`
```kotlin
package com.king.kalarm.features.auth.domain

const val MIN_PASSWORD_LENGTH = 8

private val EMAIL = Regex("""[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}""")

// Chỉ để báo lỗi sớm cho người dùng. Server vẫn phải kiểm tra lại.
fun isValidName(name: String) = name.isNotBlank()
fun isValidEmail(email: String) = EMAIL.matches(email.trim())
fun isValidPassword(password: String) = password.length >= MIN_PASSWORD_LENGTH
```


## 3. Data: mạng, token, server giả

- **DTO** là hình dạng JSON, tách khỏi model domain để server đổi tên trường không lan ra UI.
- `sendWithoutRequest` đính token ngay, không đợi bị 401 rồi mới gửi lại.
- `refreshTokens`: khi nhận 401, Ktor gọi khối này rồi tự gửi lại yêu cầu.
- Ktor **nhớ token trong bộ nhớ**. Đăng xuất hoặc đổi tài khoản phải gọi `clearToken()`, nếu không sẽ thấy dữ liệu người cũ.
- `CancellationException` phải được ném tiếp, vì đó là cách coroutine dừng.
- Server giả chỉ để phát triển: token không có chữ ký, mật khẩu nằm thẳng trong bộ nhớ.

`shared/src/commonMain/kotlin/com/king/kalarm/features/auth/data/AuthDto.kt`
```kotlin
package com.king.kalarm.features.auth.data

import kotlinx.serialization.Serializable

/** DTO: hình dạng JSON đi trên mạng. Tách khỏi [com.king.kalarm.features.auth.domain.User]. */
@Serializable
data class RegisterRequest(val name: String, val email: String, val password: String)

@Serializable
data class LoginRequest(val email: String, val password: String)

@Serializable
data class RefreshRequest(val refreshToken: String)

@Serializable
data class TokenResponse(val accessToken: String, val refreshToken: String)

@Serializable
data class UserDto(val id: String, val name: String, val email: String)
```

`shared/src/commonMain/kotlin/com/king/kalarm/features/auth/data/TokenStore.kt`
```kotlin
package com.king.kalarm.features.auth.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.first

data class Tokens(val access: String, val refresh: String)

interface TokenStore {
    suspend fun get(): Tokens?
    suspend fun save(tokens: Tokens)
    suspend fun clear()
}

/** Mã hóa chuỗi. Mỗi nền tảng dùng kho khóa riêng của hệ điều hành. */
interface TokenCipher {
    fun encrypt(plain: String): String
    /** null nếu không giải mã được (ví dụ khôi phục sao lưu sang máy khác). */
    fun decrypt(encrypted: String): String?
}

class EncryptedTokenStore(
    private val dataStore: DataStore<Preferences>,
    private val cipher: TokenCipher,
) : TokenStore {
    private val access = stringPreferencesKey("auth_access")
    private val refresh = stringPreferencesKey("auth_refresh")

    override suspend fun get(): Tokens? {
        val saved = dataStore.data.first()
        return Tokens(
            access = saved[access]?.let(cipher::decrypt) ?: return null,
            refresh = saved[refresh]?.let(cipher::decrypt) ?: return null,
        )
    }

    override suspend fun save(tokens: Tokens) {
        dataStore.edit {
            it[access] = cipher.encrypt(tokens.access)
            it[refresh] = cipher.encrypt(tokens.refresh)
        }
    }

    override suspend fun clear() {
        dataStore.edit {
            it.remove(access)
            it.remove(refresh)
        }
    }
}

/** Cho test và cho iOS tạm thời: đóng app là mất. */
class InMemoryTokenStore(private var tokens: Tokens? = null) : TokenStore {
    override suspend fun get() = tokens
    override suspend fun save(tokens: Tokens) { this.tokens = tokens }
    override suspend fun clear() { tokens = null }
}
```

`shared/src/commonMain/kotlin/com/king/kalarm/features/auth/data/AuthHttpClient.kt`
```kotlin
package com.king.kalarm.features.auth.data

import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.auth.Auth
import io.ktor.client.plugins.auth.providers.BearerTokens
import io.ktor.client.plugins.auth.providers.bearer
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.call.body
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

// Đổi thành địa chỉ thật khi có back end (bắt buộc https).
const val BASE_URL = "https://api.kalarm.test/"

fun createAuthHttpClient(engine: HttpClientEngine, tokenStore: TokenStore) = HttpClient(engine) {
    // ignoreUnknownKeys: server thêm trường mới thì app cũ không crash.
    install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
    defaultRequest {
        url(BASE_URL)
        contentType(ContentType.Application.Json)
    }
    install(Auth) {
        bearer {
            loadTokens { tokenStore.get()?.let { BearerTokens(it.access, it.refresh) } }
            // Chạy khi server trả 401: xin token mới rồi Ktor tự gửi lại yêu cầu.
            refreshTokens {
                val refresh = tokenStore.get()?.refresh ?: return@refreshTokens null
                val response: HttpResponse = client.post("auth/refresh") {
                    markAsRefreshTokenRequest()
                    setBody(RefreshRequest(refresh))
                }
                when (response.status) {
                    HttpStatusCode.OK -> {
                        val new = response.body<TokenResponse>()
                        tokenStore.save(Tokens(new.accessToken, new.refreshToken))
                        BearerTokens(new.accessToken, new.refreshToken)
                    }
                    // Refresh token hết hạn: phiên kết thúc.
                    HttpStatusCode.Unauthorized -> {
                        tokenStore.clear()
                        null
                    }
                    else -> null // server lỗi tạm thời: giữ token
                }
            }
            // Đính token ngay, trừ các đường dẫn đăng nhập/đăng ký.
            sendWithoutRequest { "auth" !in it.url.pathSegments }
        }
    }
}
```

`shared/src/commonMain/kotlin/com/king/kalarm/features/auth/data/AuthRepositoryImpl.kt`
```kotlin
package com.king.kalarm.features.auth.data

import com.king.kalarm.features.auth.domain.AuthError
import com.king.kalarm.features.auth.domain.AuthRepository
import com.king.kalarm.features.auth.domain.SessionState
import com.king.kalarm.features.auth.domain.User
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.auth.authProvider
import io.ktor.client.plugins.auth.providers.BearerAuthProvider
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.HttpStatusCode
import io.ktor.http.isSuccess
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.io.IOException

class AuthRepositoryImpl(
    private val client: HttpClient,
    private val tokenStore: TokenStore,
) : AuthRepository {
    private val state = MutableStateFlow<SessionState>(SessionState.Loading)
    override val session = state.asStateFlow()

    override suspend fun restore() {
        state.value = SessionState.Loading
        if (tokenStore.get() == null) state.value = SessionState.LoggedOut else loadUser()
    }

    override suspend fun login(email: String, password: String) =
        authenticate("auth/login", LoginRequest(email.trim(), password))

    override suspend fun register(name: String, email: String, password: String) =
        authenticate("auth/register", RegisterRequest(name.trim(), email.trim(), password))

    override suspend fun logout() {
        tokenStore.clear()
        forgetCachedToken()
        state.value = SessionState.LoggedOut
    }

    private suspend inline fun <reified T : Any> authenticate(path: String, request: T): AuthError? = try {
        val response: HttpResponse = client.post(path) { setBody(request) }
        when {
            response.status.isSuccess() -> {
                val tokens = response.body<TokenResponse>()
                tokenStore.save(Tokens(tokens.accessToken, tokens.refreshToken))
                forgetCachedToken()
                loadUser()
                null
            }
            response.status == HttpStatusCode.Unauthorized -> AuthError.InvalidCredentials
            response.status == HttpStatusCode.Conflict -> AuthError.EmailTaken
            else -> AuthError.Unknown
        }
    } catch (e: CancellationException) {
        throw e // không được nuốt lệnh hủy coroutine
    } catch (e: IOException) {
        AuthError.Network
    } catch (e: Exception) {
        AuthError.Unknown
    }

    private suspend fun loadUser() {
        state.value = try {
            val response = client.get("me")
            when {
                response.status.isSuccess() ->
                    response.body<UserDto>().let { SessionState.LoggedIn(User(it.id, it.name, it.email)) }
                // Token đã bị xóa trong refreshTokens nghĩa là phiên hết hạn thật.
                tokenStore.get() == null -> SessionState.LoggedOut
                else -> SessionState.Unavailable
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            SessionState.Unavailable
        }
    }

    // Ktor nhớ token trong bộ nhớ; phải xóa khi đổi tài khoản.
    private fun forgetCachedToken() {
        client.authProvider<BearerAuthProvider>()?.clearToken()
    }
}
```

`shared/src/commonMain/kotlin/com/king/kalarm/features/auth/data/FakeAuthServer.kt`
```kotlin
package com.king.kalarm.features.auth.data

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlin.io.encoding.Base64
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay
import kotlinx.serialization.json.Json

private data class Account(val name: String, val email: String, val password: String)

/**
 * CHỈ ĐỂ PHÁT TRIỂN. Token giả không có chữ ký nên ai cũng làm giả được.
 * Token chứa sẵn thông tin người dùng để phiên vẫn dùng được sau khi mở lại app.
 */
fun fakeAuthEngine(latency: Duration = 600.milliseconds): MockEngine {
    val accounts = mutableMapOf("demo@kalarm.dev" to Account("Stitch", "demo@kalarm.dev", "12345678"))

    return MockEngine { request ->
        delay(latency) // giả độ trễ mạng để thấy trạng thái đang tải
        when (request.url.encodedPath) {
            "/auth/register" -> {
                val body = request.json<RegisterRequest>()
                val email = body.email.lowercase()
                if (email in accounts) {
                    error(HttpStatusCode.Conflict)
                } else {
                    val account = Account(body.name, email, body.password)
                    accounts[email] = account
                    tokens(account.name, email)
                }
            }
            "/auth/login" -> {
                val body = request.json<LoginRequest>()
                val account = accounts[body.email.lowercase()]?.takeIf { it.password == body.password }
                if (account == null) error(HttpStatusCode.Unauthorized) else tokens(account.name, account.email)
            }
            "/auth/refresh" -> {
                val user = decode(request.json<RefreshRequest>().refreshToken, "refresh.")
                if (user == null) error(HttpStatusCode.Unauthorized) else tokens(user.name, user.email)
            }
            "/me" -> {
                val header = request.headers[HttpHeaders.Authorization].orEmpty()
                val user = decode(header.removePrefix("Bearer "), "access.")
                if (user == null) error(HttpStatusCode.Unauthorized) else ok(Json.encodeToString(user))
            }
            else -> error(HttpStatusCode.NotFound)
        }
    }
}

private fun MockRequestHandleScope.ok(json: String) =
    respond(json, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))

private fun MockRequestHandleScope.error(status: HttpStatusCode) =
    respond("", status, headersOf(HttpHeaders.WWWAuthenticate, "Bearer"))

private fun MockRequestHandleScope.tokens(name: String, email: String): io.ktor.client.request.HttpResponseData {
    // Base64 vì header HTTP không chứa được chữ có dấu.
    val payload = Base64.encode("$email|$name".encodeToByteArray())
    return ok(Json.encodeToString(TokenResponse("access.$payload", "refresh.$payload")))
}

private fun decode(token: String, prefix: String): UserDto? {
    if (!token.startsWith(prefix)) return null
    val (email, name) = Base64.decode(token.removePrefix(prefix)).decodeToString().split('|', limit = 2)
    return UserDto(id = email, name = name, email = email)
}

private suspend inline fun <reified T> HttpRequestData.json(): T =
    Json.decodeFromString(body.toByteArray().decodeToString())
```


### Mã hóa token trên Android

**Android Keystore** giữ khóa mã hóa trong vùng riêng của hệ thống: app nhờ mã hóa được, nhưng không lấy khóa ra được. **AES-GCM** vừa giấu nội dung vừa phát hiện dữ liệu bị sửa. **IV** là số ngẫu nhiên cho mỗi lần mã hóa, lưu công khai cạnh dữ liệu.

`shared/src/androidMain/kotlin/com/king/kalarm/features/auth/data/KeystoreTokenCipher.kt`
```kotlin
package com.king.kalarm.features.auth.data

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private const val ALIAS = "kalarm_auth"
private const val STORE = "AndroidKeyStore"
private const val ALGORITHM = "AES/GCM/NoPadding"
private const val IV_SIZE = 12

/** AES-GCM với khóa nằm trong Android Keystore: app dùng được khóa nhưng không đọc ra được. */
class KeystoreTokenCipher : TokenCipher {
    override fun encrypt(plain: String): String {
        val cipher = Cipher.getInstance(ALGORITHM).apply { init(Cipher.ENCRYPT_MODE, key()) }
        // IV khác nhau mỗi lần, không bí mật, lưu kèm phía trước.
        return Base64.encodeToString(cipher.iv + cipher.doFinal(plain.encodeToByteArray()), Base64.NO_WRAP)
    }

    override fun decrypt(encrypted: String): String? = try {
        val bytes = Base64.decode(encrypted, Base64.NO_WRAP)
        val cipher = Cipher.getInstance(ALGORITHM).apply {
            init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes, 0, IV_SIZE))
        }
        cipher.doFinal(bytes, IV_SIZE, bytes.size - IV_SIZE).decodeToString()
    } catch (e: Exception) {
        null // mất khóa hoặc dữ liệu hỏng: coi như chưa đăng nhập
    }

    private fun key(): SecretKey {
        val store = KeyStore.getInstance(STORE).apply { load(null) }
        (store.getKey(ALIAS, null) as SecretKey?)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, STORE).run {
            init(
                KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .build(),
            )
            generateKey()
        }
    }
}
```


## 4. Giao diện đăng nhập, đăng ký

**Những điều làm giao diện trông chuyên nghiệp**

| Chi tiết | Cách làm |
|---|---|
| Phân cấp rõ | logo, tiêu đề, phụ đề, thẻ form, liên kết phụ |
| Một hành động chính | một nút to đầy chiều ngang, hành động phụ là `TextButton` |
| Đồng nhất | bo góc 14 cho ô và nút, khoảng cách theo bội số 4 |
| Sáng và tối | chỉ lấy màu từ `MaterialTheme.colorScheme` |
| Bàn phím | đúng loại, nút Next/Done, `imePadding` + cuộn để không che nút |
| Đang tải | vòng quay trong nút, khóa form để không bấm hai lần |
| Lỗi | lỗi nhập dưới từng ô, lỗi server ở khung riêng |
| Mật khẩu | nút ẩn/hiện, tự điền từ trình quản lý mật khẩu |
| Màn rộng | `widthIn(max = 420.dp)` để form không bè ra |

**Kiến thức**
- **State hoisting:** `AuthScreen` chỉ nhận `state` và các hàm, không biết ViewModel. Nhờ vậy `@Preview` xem được cả trạng thái lỗi.
- `onChange { it.copy(email = value) }`: state bất biến, mỗi lần đổi tạo bản sao mới.
- `ViewModel` sống qua xoay màn hình nên chữ đang gõ không mất.
- Lỗi nhập chỉ hiện sau lần bấm đầu tiên (`showErrors`).

`shared/src/commonMain/kotlin/com/king/kalarm/features/auth/ui/AuthViewModel.kt`
```kotlin
package com.king.kalarm.features.auth.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.king.kalarm.features.auth.domain.AuthError
import com.king.kalarm.features.auth.domain.AuthRepository
import com.king.kalarm.features.auth.domain.isValidEmail
import com.king.kalarm.features.auth.domain.isValidName
import com.king.kalarm.features.auth.domain.isValidPassword
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AuthFormState(
    val isRegister: Boolean = false,
    val name: String = "",
    val email: String = "",
    val password: String = "",
    val confirm: String = "",
    /** Chỉ hiện lỗi sau khi bấm nút, tránh đỏ lè ngay khi đang gõ. */
    val showErrors: Boolean = false,
    val isSubmitting: Boolean = false,
    val error: AuthError? = null,
) {
    val nameInvalid get() = isRegister && !isValidName(name)
    val emailInvalid get() = !isValidEmail(email)
    // Lúc đăng nhập chỉ cần không trống: quy tắc độ dài có thể đổi sau khi tài khoản được tạo.
    val passwordInvalid get() = if (isRegister) !isValidPassword(password) else password.isEmpty()
    val confirmInvalid get() = isRegister && confirm != password
    val isValid get() = !nameInvalid && !emailInvalid && !passwordInvalid && !confirmInvalid
}

class AuthViewModel(private val repository: AuthRepository) : ViewModel() {
    val session = repository.session
    private val mutableForm = MutableStateFlow(AuthFormState())
    val form = mutableForm.asStateFlow()

    init {
        retry()
    }

    fun onChange(change: (AuthFormState) -> AuthFormState) {
        mutableForm.update { change(it).copy(error = null) }
    }

    fun toggleMode() {
        mutableForm.update { AuthFormState(isRegister = !it.isRegister, email = it.email) }
    }

    fun submit() {
        val current = mutableForm.value
        if (current.isSubmitting) return
        if (!current.isValid) {
            mutableForm.update { it.copy(showErrors = true) }
            return
        }
        mutableForm.update { it.copy(isSubmitting = true, error = null) }
        viewModelScope.launch {
            val error = if (current.isRegister) {
                repository.register(current.name, current.email, current.password)
            } else {
                repository.login(current.email, current.password)
            }
            // Thành công thì xóa sạch form để mật khẩu không nằm lại trong bộ nhớ.
            mutableForm.update {
                if (error == null) AuthFormState() else it.copy(isSubmitting = false, error = error)
            }
        }
    }

    fun retry() {
        viewModelScope.launch { repository.restore() }
    }

    fun logout() {
        viewModelScope.launch { repository.logout() }
    }
}
```

`shared/src/commonMain/kotlin/com/king/kalarm/features/auth/ui/component/AuthTextField.kt`
```kotlin
package com.king.kalarm.features.auth.ui.component

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import kalarm.shared.generated.resources.Res
import kalarm.shared.generated.resources.auth_hide_password
import kalarm.shared.generated.resources.auth_show_password
import org.jetbrains.compose.resources.stringResource

/** Ô nhập dùng chung cho đăng nhập và đăng ký. */
@Composable
fun AuthTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    icon: ImageVector,
    autofill: ContentType,
    error: String?,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Next,
    onDone: () -> Unit = {},
) {
    val isPassword = keyboardType == KeyboardType.Password
    var visible by remember { mutableStateOf(false) }

    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        // contentType: để trình quản lý mật khẩu biết đường tự điền.
        modifier = modifier.fillMaxWidth().semantics { contentType = autofill },
        enabled = enabled,
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        label = { Text(label) },
        leadingIcon = { Icon(icon, contentDescription = null) },
        trailingIcon = if (!isPassword) {
            null
        } else {
            {
                IconButton(onClick = { visible = !visible }) {
                    Icon(
                        if (visible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                        stringResource(if (visible) Res.string.auth_hide_password else Res.string.auth_show_password),
                    )
                }
            }
        },
        visualTransformation = if (isPassword && !visible) PasswordVisualTransformation() else VisualTransformation.None,
        isError = error != null,
        supportingText = error?.let { { Text(it) } },
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
    )
}
```

`shared/src/commonMain/kotlin/com/king/kalarm/features/auth/ui/AuthScreen.kt`
```kotlin
package com.king.kalarm.features.auth.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.king.kalarm.core.ui.KalarmTheme
import com.king.kalarm.features.auth.domain.AuthError
import com.king.kalarm.features.auth.domain.MIN_PASSWORD_LENGTH
import com.king.kalarm.features.auth.ui.component.AuthTextField
import kalarm.shared.generated.resources.*
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

@Composable
fun AuthScreen(
    state: AuthFormState,
    onChange: ((AuthFormState) -> AuthFormState) -> Unit,
    onSubmit: () -> Unit,
    onToggleMode: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(colors.primaryContainer, colors.surface))),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            // Cuộn được + imePadding: bàn phím hiện lên không che nút.
            modifier = Modifier.safeDrawingPadding().imePadding().verticalScroll(rememberScrollState())
                .widthIn(max = 420.dp).fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Header(state.isRegister)
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = colors.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
            ) {
                Form(state, onChange, onSubmit)
            }
            TextButton(onClick = onToggleMode, enabled = !state.isSubmitting) {
                Text(stringResource(if (state.isRegister) Res.string.auth_have_account else Res.string.auth_no_account))
            }
        }
    }
}

@Composable
private fun Header(isRegister: Boolean) {
    val colors = MaterialTheme.colorScheme
    Box(Modifier.size(72.dp).background(colors.primary, CircleShape), contentAlignment = Alignment.Center) {
        Icon(painterResource(Res.drawable.ic_alarm), null, Modifier.size(36.dp), tint = colors.onPrimary)
    }
    Text(
        stringResource(if (isRegister) Res.string.auth_register_title else Res.string.auth_login_title),
        style = MaterialTheme.typography.headlineMedium,
        fontWeight = FontWeight.Bold,
        color = colors.onSurface,
        textAlign = TextAlign.Center,
    )
    Text(
        stringResource(if (isRegister) Res.string.auth_register_subtitle else Res.string.auth_login_subtitle),
        color = colors.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun Form(
    state: AuthFormState,
    onChange: ((AuthFormState) -> AuthFormState) -> Unit,
    onSubmit: () -> Unit,
) {
    val enabled = !state.isSubmitting
    // Chỉ trả về chuỗi lỗi khi đã bấm nút và ô đó sai.
    @Composable
    fun errorIf(invalid: Boolean, text: String) = text.takeIf { state.showErrors && invalid }

    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (state.isRegister) {
            AuthTextField(
                value = state.name,
                onValueChange = { value -> onChange { it.copy(name = value) } },
                label = stringResource(Res.string.auth_name),
                icon = Icons.Rounded.Person,
                autofill = ContentType.PersonFullName,
                error = errorIf(state.nameInvalid, stringResource(Res.string.auth_name_required)),
                enabled = enabled,
            )
        }
        AuthTextField(
            value = state.email,
            onValueChange = { value -> onChange { it.copy(email = value) } },
            label = stringResource(Res.string.auth_email),
            icon = Icons.Rounded.Email,
            autofill = ContentType.EmailAddress,
            error = errorIf(state.emailInvalid, stringResource(Res.string.auth_email_invalid)),
            enabled = enabled,
            keyboardType = KeyboardType.Email,
        )
        AuthTextField(
            value = state.password,
            onValueChange = { value -> onChange { it.copy(password = value) } },
            label = stringResource(Res.string.auth_password),
            icon = Icons.Rounded.Lock,
            autofill = if (state.isRegister) ContentType.NewPassword else ContentType.Password,
            error = errorIf(
                state.passwordInvalid,
                if (state.isRegister) {
                    stringResource(Res.string.auth_password_short, MIN_PASSWORD_LENGTH)
                } else {
                    stringResource(Res.string.auth_password_required)
                },
            ),
            enabled = enabled,
            keyboardType = KeyboardType.Password,
            imeAction = if (state.isRegister) ImeAction.Next else ImeAction.Done,
            onDone = onSubmit,
        )
        if (state.isRegister) {
            AuthTextField(
                value = state.confirm,
                onValueChange = { value -> onChange { it.copy(confirm = value) } },
                label = stringResource(Res.string.auth_confirm_password),
                icon = Icons.Rounded.Lock,
                autofill = ContentType.NewPassword,
                error = errorIf(state.confirmInvalid, stringResource(Res.string.auth_password_mismatch)),
                enabled = enabled,
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Done,
                onDone = onSubmit,
            )
        }
        state.error?.let { ErrorBanner(it) }
        Button(
            onClick = onSubmit,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            shape = RoundedCornerShape(14.dp),
        ) {
            if (state.isSubmitting) {
                CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
            } else {
                Text(stringResource(if (state.isRegister) Res.string.auth_register else Res.string.auth_login))
            }
        }
    }
}

@Composable
private fun ErrorBanner(error: AuthError) {
    val message = stringResource(
        when (error) {
            AuthError.InvalidCredentials -> Res.string.auth_error_credentials
            AuthError.EmailTaken -> Res.string.auth_error_email_taken
            AuthError.Network -> Res.string.auth_error_network
            AuthError.Unknown -> Res.string.auth_error_unknown
        },
    )
    Text(
        message,
        // liveRegion: TalkBack đọc lỗi ngay khi nó xuất hiện.
        modifier = Modifier.fillMaxWidth()
            .background(MaterialTheme.colorScheme.errorContainer, RoundedCornerShape(12.dp))
            .padding(12.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        color = MaterialTheme.colorScheme.onErrorContainer,
    )
}

@Preview
@Composable
private fun LoginPreview() = KalarmTheme { AuthScreen(AuthFormState(), {}, {}, {}) }

@Preview
@Composable
private fun RegisterErrorPreview() = KalarmTheme {
    AuthScreen(AuthFormState(isRegister = true, showErrors = true, error = AuthError.EmailTaken), {}, {}, {})
}
```


Thêm các dòng này vào trước `</resources>` trong `shared/src/commonMain/composeResources/values/strings.xml` (nếu bạn đã làm đa ngôn ngữ: bản tiếng Anh vào `values/`, bản này vào `values-vi/`):

```xml
    <string name="auth_login_title">Chào mừng trở lại</string>
    <string name="auth_login_subtitle">Đăng nhập để tiếp tục</string>
    <string name="auth_register_title">Tạo tài khoản</string>
    <string name="auth_register_subtitle">Chỉ mất một phút</string>
    <string name="auth_name">Họ và tên</string>
    <string name="auth_email">Email</string>
    <string name="auth_password">Mật khẩu</string>
    <string name="auth_confirm_password">Nhập lại mật khẩu</string>
    <string name="auth_show_password">Hiện mật khẩu</string>
    <string name="auth_hide_password">Ẩn mật khẩu</string>
    <string name="auth_login">Đăng nhập</string>
    <string name="auth_register">Đăng ký</string>
    <string name="auth_logout">Đăng xuất</string>
    <string name="auth_retry">Thử lại</string>
    <string name="auth_no_account">Chưa có tài khoản? Đăng ký</string>
    <string name="auth_have_account">Đã có tài khoản? Đăng nhập</string>
    <string name="auth_name_required">Hãy nhập họ tên</string>
    <string name="auth_email_invalid">Email chưa đúng</string>
    <string name="auth_password_short">Mật khẩu cần ít nhất %1$d ký tự</string>
    <string name="auth_password_required">Hãy nhập mật khẩu</string>
    <string name="auth_password_mismatch">Mật khẩu không khớp</string>
    <string name="auth_error_credentials">Email hoặc mật khẩu không đúng</string>
    <string name="auth_error_email_taken">Email này đã được đăng ký</string>
    <string name="auth_error_network">Không kết nối được. Kiểm tra mạng rồi thử lại.</string>
    <string name="auth_error_unknown">Có lỗi xảy ra. Thử lại sau.</string>
```

## 5. Profile và điều hướng

Xóa `features/profile/presentation/ProfileScreen.kt`, tạo file mới ở `ui` cho giống các feature khác:

`shared/src/commonMain/kotlin/com/king/kalarm/features/profile/ui/ProfileScreen.kt`
```kotlin
package com.king.kalarm.features.profile.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.king.kalarm.core.ui.KalarmTheme
import com.king.kalarm.features.auth.domain.User
import kalarm.shared.generated.resources.Res
import kalarm.shared.generated.resources.auth_logout
import kalarm.shared.generated.resources.stitch
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

@Composable
fun ProfileScreen(user: User, onLogout: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Image(
            painter = painterResource(Res.drawable.stitch),
            contentDescription = null, // ảnh trang trí, tên ngay bên dưới đã đủ
            modifier = Modifier.size(120.dp).clip(CircleShape),
            contentScale = ContentScale.Crop,
        )
        Text(user.name, style = MaterialTheme.typography.headlineSmall)
        Text(user.email, color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedButton(onClick = onLogout, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
            Text(stringResource(Res.string.auth_logout))
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun ProfileScreenPreview() =
    KalarmTheme { ProfileScreen(User("1", "Stitch", "demo@kalarm.dev"), onLogout = {}) }
```


**Điều hướng theo trạng thái:** không có lệnh "chuyển sang màn chính". Đăng nhập xong thì `session` đổi và Compose tự vẽ màn khác. Nút Back cũng không quay về được màn đăng nhập.

Thay toàn bộ `shared/src/commonMain/kotlin/com/king/kalarm/App.kt`:

`shared/src/commonMain/kotlin/com/king/kalarm/App.kt`
```kotlin
package com.king.kalarm

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.king.kalarm.TabIcon.Vector
import com.king.kalarm.core.ui.KalarmTheme
import com.king.kalarm.features.alarm.ui.AlarmScreen
import com.king.kalarm.features.auth.domain.SessionState
import com.king.kalarm.features.auth.domain.User
import com.king.kalarm.features.auth.ui.AuthScreen
import com.king.kalarm.features.auth.ui.AuthViewModel
import com.king.kalarm.features.focus_tracking.ui.FocusTrackingScreen
import com.king.kalarm.features.pomodoro.ui.PomodoroScreen
import com.king.kalarm.features.profile.ui.ProfileScreen
import com.king.kalarm.features.rewards.ui.RewardsScreen
import kalarm.shared.generated.resources.Res
import kalarm.shared.generated.resources.auth_error_network
import kalarm.shared.generated.resources.auth_logout
import kalarm.shared.generated.resources.auth_retry
import kalarm.shared.generated.resources.ic_alarm
import kalarm.shared.generated.resources.ic_timer
import kalarm.shared.generated.resources.tab_alarm
import kalarm.shared.generated.resources.tab_focus_tracking
import kalarm.shared.generated.resources.tab_pomodoro
import kalarm.shared.generated.resources.tab_profile
import kalarm.shared.generated.resources.tab_rewards
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

private enum class Tab(val title: StringResource, val icon: TabIcon) {
    Alarm(Res.string.tab_alarm, TabIcon.Resource(Res.drawable.ic_alarm)),
    Pomodoro(Res.string.tab_pomodoro, TabIcon.Resource(Res.drawable.ic_timer)),
    FocusTracking(Res.string.tab_focus_tracking, Vector(Icons.AutoMirrored.Rounded.ShowChart)),
    Rewards(Res.string.tab_rewards, Vector(Icons.Rounded.EmojiEvents)),
    Profile(Res.string.tab_profile, Vector(Icons.Rounded.Person)),
}

private sealed interface TabIcon {
    data class Resource(val icon: DrawableResource) : TabIcon
    data class Vector(val icon: ImageVector) : TabIcon
}

/** Gốc của giao diện, dùng chung cho Android và iOS. */
@Composable
fun App(auth: AuthViewModel = koinViewModel()) {
    KalarmTheme {
        val session by auth.session.collectAsStateWithLifecycle()
        val form by auth.form.collectAsStateWithLifecycle()

        // Surface cho màu nền và màu chữ đúng ở những màn không có Scaffold.
        Surface(Modifier.fillMaxSize()) {
            when (val current = session) {
                SessionState.Loading -> Centered { CircularProgressIndicator() }
                SessionState.LoggedOut -> AuthScreen(form, auth::onChange, auth::submit, auth::toggleMode)
                SessionState.Unavailable -> Centered {
                    Text(stringResource(Res.string.auth_error_network))
                    Button(onClick = auth::retry) { Text(stringResource(Res.string.auth_retry)) }
                    TextButton(onClick = auth::logout) { Text(stringResource(Res.string.auth_logout)) }
                }
                is SessionState.LoggedIn -> MainScreen(current.user, onLogout = auth::logout)
            }
        }
    }
}

@Composable
private fun Centered(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        content = content,
    )
}

/** Các tab, chỉ vào được khi đã đăng nhập. */
@Composable
private fun MainScreen(user: User, onLogout: () -> Unit) {
    // remember: giữ giá trị giữa các lần vẽ lại. Saveable: giữ cả khi xoay màn hình.
    var tab by rememberSaveable { mutableStateOf(Tab.Alarm) }

    Scaffold(
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach { item ->
                    NavigationBarItem(
                        selected = tab == item,
                        onClick = { tab = item },
                        // Nhãn chữ bên dưới đã mô tả đủ nên icon không cần mô tả riêng.
                        icon = { TabIconView(item.icon) },
                        label = { Text(stringResource(item.title)) },
                    )
                }
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding).consumeWindowInsets(padding)) {
            when (tab) {
                Tab.Alarm -> AlarmScreen()
                Tab.Pomodoro -> PomodoroScreen()
                Tab.FocusTracking -> FocusTrackingScreen()
                Tab.Rewards -> RewardsScreen()
                Tab.Profile -> ProfileScreen(user, onLogout)
            }
        }
    }
}

@Composable
private fun TabIconView(icon: TabIcon) {
    when (icon) {
        is TabIcon.Resource -> {
            Icon(
                painter = painterResource(icon.icon),
                contentDescription = null,
            )
        }

        is TabIcon.Vector -> {
            Icon(
                imageVector = icon.icon,
                contentDescription = null,
            )
        }
    }
}
```


## 6. Lắp ráp bằng Koin

`shared/src/commonMain/kotlin/com/king/kalarm/di/AppModule.kt`
```diff
@@
 import com.king.kalarm.features.alarm.domain.usecase.SetAlarmEnabled
 import com.king.kalarm.features.alarm.domain.usecase.SnoozeAlarm
 import com.king.kalarm.features.alarm.ui.AlarmViewModel
+import com.king.kalarm.features.auth.data.AuthRepositoryImpl
+import com.king.kalarm.features.auth.data.createAuthHttpClient
+import com.king.kalarm.features.auth.data.fakeAuthEngine
+import com.king.kalarm.features.auth.domain.AuthRepository
+import com.king.kalarm.features.auth.ui.AuthViewModel
 import com.king.kalarm.features.focus_tracking.ui.FocusTrackingViewModel
 import com.king.kalarm.features.pomodoro.data.repository.PomodoroRepositoryImpl
 import com.king.kalarm.features.pomodoro.domain.PomodoroController
 import com.king.kalarm.features.pomodoro.domain.repository.PomodoroRepository
 import com.king.kalarm.features.pomodoro.ui.PomodoroViewModel
+import io.ktor.client.engine.HttpClientEngine
 import org.koin.core.context.startKoin
 import org.koin.core.module.Module
 import org.koin.core.module.dsl.factoryOf
@@
     factoryOf(::RescheduleAlarms)
     singleOf(::PomodoroController) // phải là single: khóa Mutex bên trong cần dùng chung
 
+    // Đổi sang server thật: thay dòng này bằng engine OkHttp trong androidModule.
+    single<HttpClientEngine> { fakeAuthEngine() }
+    single { createAuthHttpClient(get(), get()) }
+    singleOf(::AuthRepositoryImpl) bind AuthRepository::class
+
+    viewModelOf(::AuthViewModel)
     viewModelOf(::AlarmViewModel)
     viewModelOf(::PomodoroViewModel)
     viewModelOf(::FocusTrackingViewModel)
```

`androidApp/src/main/kotlin/com/king/kalarm/KalarmApplication.kt`
```diff
@@
 import com.king.kalarm.core.data.createPreferences
 import com.king.kalarm.di.initKoin
 import com.king.kalarm.features.alarm.domain.system.AlarmScheduler
+import com.king.kalarm.features.auth.data.EncryptedTokenStore
+import com.king.kalarm.features.auth.data.KeystoreTokenCipher
+import com.king.kalarm.features.auth.data.TokenStore
 import com.king.kalarm.features.pomodoro.domain.system.PomodoroReminder
 import com.king.kalarm.pomodoro.AndroidPomodoroReminder
 import kotlinx.coroutines.CoroutineScope
@@
 private val androidModule = module {
     single { createDatabase(androidContext()) }
     single { createPreferences(androidContext()) }
+    single<TokenStore> { EncryptedTokenStore(get(), KeystoreTokenCipher()) }
     singleOf(::AndroidAlarmScheduler) bind AlarmScheduler::class
     singleOf(::AndroidPomodoroReminder) bind PomodoroReminder::class
     singleOf(::RingingState)
```

iOS chưa làm nhưng cần dòng này để chạy được:

`shared/src/iosMain/kotlin/com/king/kalarm/di/IosModule.kt`
```diff
@@
 import com.king.kalarm.core.data.createPreferences
 import com.king.kalarm.features.alarm.domain.model.Alarm
 import com.king.kalarm.features.alarm.domain.system.AlarmScheduler
+import com.king.kalarm.features.auth.data.InMemoryTokenStore
+import com.king.kalarm.features.auth.data.TokenStore
 import com.king.kalarm.features.pomodoro.domain.model.PomodoroPhase
 import com.king.kalarm.features.pomodoro.domain.model.PomodoroState
 import com.king.kalarm.features.pomodoro.domain.system.PomodoroReminder
@@
 val iosModule = module {
     single { createDatabase() }
     single { createPreferences() }
+    // shortcut: iOS chưa lưu phiên; làm bằng Keychain khi phát hành iOS.
+    single<TokenStore> { InMemoryTokenStore() }
     single<AlarmScheduler> { UnsupportedAlarmScheduler() }
     single<PomodoroReminder> { SilentPomodoroReminder() }
 }
```


## 7. Test

Test chạy trên máy tính, dùng đúng server giả, không cần điện thoại.

`shared/src/commonTest/kotlin/com/king/kalarm/auth/AuthRepositoryTest.kt`
```kotlin
package com.king.kalarm.auth

import com.king.kalarm.features.auth.data.AuthRepositoryImpl
import com.king.kalarm.features.auth.data.InMemoryTokenStore
import com.king.kalarm.features.auth.data.Tokens
import com.king.kalarm.features.auth.data.createAuthHttpClient
import com.king.kalarm.features.auth.data.fakeAuthEngine
import com.king.kalarm.features.auth.domain.AuthError
import com.king.kalarm.features.auth.domain.SessionState
import com.king.kalarm.features.auth.domain.isValidEmail
import com.king.kalarm.features.auth.domain.isValidPassword
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.mock.MockEngine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException

class AuthRepositoryTest {
    private val store = InMemoryTokenStore()

    private fun repository(engine: HttpClientEngine = fakeAuthEngine(Duration.ZERO)) =
        AuthRepositoryImpl(createAuthHttpClient(engine, store), store)

    private fun AuthRepositoryImpl.userName() = assertIs<SessionState.LoggedIn>(session.value).user.name

    @Test
    fun registerThenLogoutThenLoginAsAnotherUser() = runTest {
        val repository = repository()
        assertNull(repository.register("Nguyễn An", "an@example.com", "password1"))
        assertEquals("Nguyễn An", repository.userName())

        repository.logout()
        assertEquals(SessionState.LoggedOut, repository.session.value)
        assertNull(store.get())

        assertNull(repository.login("demo@kalarm.dev", "12345678"))
        assertEquals("Stitch", repository.userName()) // không còn token cũ trong bộ nhớ
    }

    @Test
    fun serverRejections() = runTest {
        val repository = repository()
        assertEquals(AuthError.InvalidCredentials, repository.login("demo@kalarm.dev", "wrong-password"))
        assertEquals(AuthError.EmailTaken, repository.register("X", "demo@kalarm.dev", "password1"))
    }

    @Test
    fun expiredAccessTokenIsRefreshed() = runTest {
        val repository = repository()
        repository.login("demo@kalarm.dev", "12345678")
        store.save(Tokens("expired", store.get()!!.refresh))

        val reopened = repository() // như mở lại app
        reopened.restore()
        assertEquals("Stitch", reopened.userName())
    }

    @Test
    fun expiredRefreshTokenLogsOut() = runTest {
        store.save(Tokens("expired", "expired"))
        val repository = repository()
        repository.restore()
        assertEquals(SessionState.LoggedOut, repository.session.value)
        assertNull(store.get())
    }

    @Test
    fun offlineKeepsSession() = runTest {
        store.save(Tokens("a", "r"))
        val repository = repository(MockEngine { throw IOException("offline") })
        repository.restore()
        assertEquals(SessionState.Unavailable, repository.session.value)
        assertEquals(Tokens("a", "r"), store.get())
        assertEquals(AuthError.Network, repository.login("a@b.co", "password1"))
    }

    @Test
    fun validation() {
        assertTrue(isValidEmail(" demo@kalarm.dev "))
        assertFalse(isValidEmail("demo@kalarm"))
        assertFalse(isValidPassword("1234567"))
        assertTrue(isValidPassword("12345678"))
    }
}
```


```bash
./gradlew :shared:testAndroidHostTest
```

Build app:

```bash
./gradlew :androidApp:assembleDebug
```

Nếu Terminal báo không tìm thấy Java:

```bash
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
```

## 8. Tự kiểm tra trên điện thoại

Tài khoản thử: `demo@kalarm.dev` / `12345678`.

- [ ] Bấm Đăng nhập khi để trống: hiện lỗi dưới từng ô.
- [ ] Sai mật khẩu: hiện khung lỗi.
- [ ] Đăng ký email mới: vào app, Profile đúng tên và email.
- [ ] Đăng ký `demo@kalarm.dev`: báo email đã dùng.
- [ ] Đóng hẳn app, mở lại: vẫn đăng nhập.
- [ ] Đăng xuất: về màn đăng nhập, ô mật khẩu trống.
- [ ] Chế độ tối, xoay ngang, bàn phím đang mở: không bị che, chữ đọc rõ.

## 9. Khi có back end thật

1. API khớp bảng trong bản thiết kế, chạy **https**.
2. Thêm `ktor-client-okhttp` vào `androidApp`, đăng ký `single<HttpClientEngine> { OkHttp.create() }` trong `androidModule`.
3. Xóa dòng `fakeAuthEngine()` trong `sharedModule`. iOS thì dùng `ktor-client-darwin`.
4. Đổi `BASE_URL`, thêm `<uses-permission android:name="android.permission.INTERNET" />`.
5. Xóa `FakeAuthServer.kt` và thư viện `ktor-client-mock` (chuyển sang `commonTest`, test cần sửa lại cho server giả riêng).
6. Server băm mật khẩu, giới hạn số lần thử, và có API thu hồi refresh token khi đăng xuất.

**Lưu ý hiện tại:** báo thức và lịch sử Pomodoro chưa tách theo tài khoản. Đăng xuất không xóa chúng, và báo thức vẫn reo.

<!-- code-day-du -->
## Giải thích 5W1H

| File / khối | What | When | Where | Why | How |
|---|---|---|---|---|---|
| `AuthRepository, SessionState` | hợp đồng và trạng thái phiên | mọi thao tác tài khoản | domain | UI không biết mạng | interface + sealed |
| `AuthValidation` | quy tắc nhập | khi bấm nút | domain | báo lỗi sớm, test được | hàm thuần |
| `AuthDto` | JSON | mỗi request | data | API đổi không lan ra UI | `@Serializable` |
| `AuthHttpClient` | client HTTP | một lần, qua Koin | data | token gắn và làm mới một chỗ | plugin `Auth` |
| `AuthRepositoryImpl` | xử lý đăng nhập | ViewModel gọi | data | đổi mã HTTP thành lỗi có nghĩa | `StateFlow` |
| `TokenStore, KeystoreTokenCipher` | lưu token mã hóa | đăng nhập, mở app | data, `androidMain` | không để token dạng chữ thường | DataStore + AES-GCM |
| `FakeAuthServer` | server giả | khi chưa có back end | data | chạy được luồng thật | `MockEngine` |
| `AuthViewModel` | state form và phiên | sống cùng Activity | ui | giữ chữ khi xoay máy | `update`, `viewModelScope` |
| `AuthScreen, AuthTextField` | giao diện | chưa đăng nhập | ui | dùng lại ô nhập, Preview được | Material 3 |
| `AuthRepositoryTest` | test luồng | CI | `commonTest` | bắt lỗi làm mới token, mất mạng | server giả |

## Bản đầy đủ của các file phải sửa

Phía trên chỉ ghi phần thay đổi (diff). Dưới đây là toàn bộ file sau khi sửa, để đọc hoặc đối chiếu. Bản này đã build được.

### `gradle/libs.versions.toml`

```toml
[versions]
# Android Studio Panda 4 (2025.3.4) chỉ hỗ trợ tới AGP 9.2 và Kotlin 2.4. Nâng Studio trước khi nâng hai dòng agp, kotlin.
agp = "9.2.1"
android-compileSdk = "37"
android-compileSdkMinor = "1"
android-minSdk = "24"
android-targetSdk = "37"
androidx-activity = "1.13.0"
androidx-lifecycle = "2.11.1"
androidx-testRunner = "1.7.0"
composeMultiplatform = "1.13.0"
kotlin = "2.4.21"
ktor = "3.6.3"
material3 = "1.13.0"
coroutines = "1.11.0"
datastore = "1.3.0"
datetime = "0.8.0"
koin = "4.2.2"
ksp = "2.3.16"
room = "2.8.5"
sqlite = "2.6.2"

[libraries]
androidx-lifecycle-viewmodelCompose = { module = "androidx.lifecycle:lifecycle-viewmodel-compose", version.ref = "androidx-lifecycle" }
androidx-lifecycle-runtimeCompose = { module = "androidx.lifecycle:lifecycle-runtime-compose", version.ref = "androidx-lifecycle" }
compose-runtime = { module = "org.jetbrains.compose.runtime:runtime", version.ref = "composeMultiplatform" }
compose-foundation = { module = "org.jetbrains.compose.foundation:foundation", version.ref = "composeMultiplatform" }
compose-material3 = { module = "org.jetbrains.compose.material3:material3", version.ref = "material3" }
compose-ui = { module = "org.jetbrains.compose.ui:ui", version.ref = "composeMultiplatform" }
compose-components-resources = { module = "org.jetbrains.compose.components:components-resources", version.ref = "composeMultiplatform" }
compose-uiToolingPreview = { module = "org.jetbrains.compose.ui:ui-tooling-preview", version.ref = "composeMultiplatform" }
androidx-testRunner = { module = "androidx.test:runner", version.ref = "androidx-testRunner" }
androidx-activity-compose = { module = "androidx.activity:activity-compose", version.ref = "androidx-activity" }
compose-uiTooling = { module = "org.jetbrains.compose.ui:ui-tooling", version.ref = "composeMultiplatform" }
kotlin-test = { module = "org.jetbrains.kotlin:kotlin-test", version.ref = "kotlin" }
kotlinx-coroutines-core = { module = "org.jetbrains.kotlinx:kotlinx-coroutines-core", version.ref = "coroutines" }
kotlinx-coroutines-test = { module = "org.jetbrains.kotlinx:kotlinx-coroutines-test", version.ref = "coroutines" }
kotlinx-datetime = { module = "org.jetbrains.kotlinx:kotlinx-datetime", version.ref = "datetime" }
koin-core = { module = "io.insert-koin:koin-core", version.ref = "koin" }
koin-android = { module = "io.insert-koin:koin-android", version.ref = "koin" }
koin-compose-viewmodel = { module = "io.insert-koin:koin-compose-viewmodel", version.ref = "koin" }
androidx-datastore-preferences = { module = "androidx.datastore:datastore-preferences", version.ref = "datastore" }
androidx-room-runtime = { module = "androidx.room:room-runtime", version.ref = "room" }
androidx-room-compiler = { module = "androidx.room:room-compiler", version.ref = "room" }
androidx-sqlite-bundled = { module = "androidx.sqlite:sqlite-bundled", version.ref = "sqlite" }

ktor-client-core = { module = "io.ktor:ktor-client-core", version.ref = "ktor" }
ktor-client-content-negotiation = { module = "io.ktor:ktor-client-content-negotiation", version.ref = "ktor" }
ktor-client-auth = { module = "io.ktor:ktor-client-auth", version.ref = "ktor" }
ktor-client-mock = { module = "io.ktor:ktor-client-mock", version.ref = "ktor" }
ktor-serialization-json = { module = "io.ktor:ktor-serialization-kotlinx-json", version.ref = "ktor" }

[plugins]
kotlinSerialization = { id = "org.jetbrains.kotlin.plugin.serialization", version.ref = "kotlin" }
androidApplication = { id = "com.android.application", version.ref = "agp" }
androidMultiplatformLibrary = { id = "com.android.kotlin.multiplatform.library", version.ref = "agp" }
composeMultiplatform = { id = "org.jetbrains.compose", version.ref = "composeMultiplatform" }
composeCompiler = { id = "org.jetbrains.kotlin.plugin.compose", version.ref = "kotlin" }
kotlinMultiplatform = { id = "org.jetbrains.kotlin.multiplatform", version.ref = "kotlin" }
ksp = { id = "com.google.devtools.ksp", version.ref = "ksp" }
room = { id = "androidx.room", version.ref = "room" }
```

### `shared/build.gradle.kts`

```kotlin
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidMultiplatformLibrary)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room)
    alias(libs.plugins.kotlinSerialization)
}

kotlin {
    compilerOptions {
        // Room cần "expect object"; tính năng này còn gắn nhãn Beta nên trình biên dịch cảnh báo.
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }
    listOf(
        iosArm64(),
        iosSimulatorArm64()
    ).forEach { iosTarget ->
        iosTarget.binaries.framework {
            baseName = "Shared"
            isStatic = true
        }
    }
    android {
        namespace = "com.king.kalarm.shared"
        compileSdk {
            version = release(libs.versions.android.compileSdk.get().toInt()) {
                minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt()
            }
        }
        minSdk = libs.versions.android.minSdk.get().toInt()
        compilerOptions {
            jvmTarget = JvmTarget.JVM_11
        }
        androidResources {
            enable = true
        }
        withHostTest {
            isIncludeAndroidResources = true
        }
        withDeviceTestBuilder {
            sourceSetTreeName = "test"
        }.configure {
            instrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        }
    }
    sourceSets {
        androidMain.dependencies {
            implementation(libs.compose.uiToolingPreview)
            implementation(libs.compose.uiTooling)
        }
        commonMain.dependencies {
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.material3)
            implementation(libs.compose.ui)
            implementation(libs.compose.components.resources)
            implementation(libs.compose.uiToolingPreview)
            implementation(libs.androidx.lifecycle.viewmodelCompose)
            implementation(libs.androidx.lifecycle.runtimeCompose)
            // "api": module androidApp cũng nhìn thấy các thư viện này vì chúng
            // xuất hiện trong khai báo public của shared (Flow, LocalTime, Module...).
            api(libs.kotlinx.coroutines.core)
            api(libs.kotlinx.datetime)
            api(libs.koin.core)
            implementation(libs.koin.compose.viewmodel)
            api(libs.androidx.datastore.preferences)
            api(libs.androidx.room.runtime)
            implementation(libs.androidx.sqlite.bundled)
            implementation(compose.materialIconsExtended)
            implementation(libs.ktor.client.core)
            implementation(libs.ktor.client.content.negotiation)
            implementation(libs.ktor.client.auth)
            implementation(libs.ktor.serialization.json)
            // Server giả. Bỏ dòng này khi đã có back end.
            implementation(libs.ktor.client.mock)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.kotlinx.coroutines.test)
        }
        getByName("androidDeviceTest").dependencies {
            implementation(libs.androidx.testRunner)
        }
    }
}

// Room lưu lược đồ từng phiên bản database ở đây để viết và kiểm tra migration.
room {
    schemaDirectory("$projectDir/schemas")
}

dependencies {
    androidRuntimeClasspath(libs.compose.uiTooling)
    // KSP sinh code Room riêng cho từng nền tảng.
    add("kspAndroid", libs.androidx.room.compiler)
    add("kspIosArm64", libs.androidx.room.compiler)
    add("kspIosSimulatorArm64", libs.androidx.room.compiler)
}
```

### `shared/src/commonMain/kotlin/com/king/kalarm/di/AppModule.kt`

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
import com.king.kalarm.features.auth.data.AuthRepositoryImpl
import com.king.kalarm.features.auth.data.createAuthHttpClient
import com.king.kalarm.features.auth.data.fakeAuthEngine
import com.king.kalarm.features.auth.domain.AuthRepository
import com.king.kalarm.features.auth.ui.AuthViewModel
import com.king.kalarm.features.focus_tracking.ui.FocusTrackingViewModel
import com.king.kalarm.features.pomodoro.data.repository.PomodoroRepositoryImpl
import com.king.kalarm.features.pomodoro.domain.PomodoroController
import com.king.kalarm.features.pomodoro.domain.repository.PomodoroRepository
import com.king.kalarm.features.pomodoro.ui.PomodoroViewModel
import io.ktor.client.engine.HttpClientEngine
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

    // Đổi sang server thật: thay dòng này bằng engine OkHttp trong androidModule.
    single<HttpClientEngine> { fakeAuthEngine() }
    single { createAuthHttpClient(get(), get()) }
    singleOf(::AuthRepositoryImpl) bind AuthRepository::class

    viewModelOf(::AuthViewModel)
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

### `androidApp/src/main/kotlin/com/king/kalarm/KalarmApplication.kt`

```kotlin
package com.king.kalarm

import android.app.Application
import com.king.kalarm.alarm.AndroidAlarmScheduler
import com.king.kalarm.alarm.RingingState
import com.king.kalarm.core.data.createDatabase
import com.king.kalarm.core.data.createPreferences
import com.king.kalarm.di.initKoin
import com.king.kalarm.features.alarm.domain.system.AlarmScheduler
import com.king.kalarm.features.auth.data.EncryptedTokenStore
import com.king.kalarm.features.auth.data.KeystoreTokenCipher
import com.king.kalarm.features.auth.data.TokenStore
import com.king.kalarm.features.pomodoro.domain.system.PomodoroReminder
import com.king.kalarm.pomodoro.AndroidPomodoroReminder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module

/** Phần lắp ráp riêng của Android, bù vào chỗ trống mà sharedModule để lại. */
private val androidModule = module {
    single { createDatabase(androidContext()) }
    single { createPreferences(androidContext()) }
    single<TokenStore> { EncryptedTokenStore(get(), KeystoreTokenCipher()) }
    singleOf(::AndroidAlarmScheduler) bind AlarmScheduler::class
    singleOf(::AndroidPomodoroReminder) bind PomodoroReminder::class
    singleOf(::RingingState)
    // Coroutine sống cùng app. SupervisorJob: một việc lỗi không kéo các việc khác hủy theo.
    single { CoroutineScope(SupervisorJob() + Dispatchers.Default) }
}

/** Android tạo lớp này trước mọi Activity, Service, Receiver, nên Koin luôn sẵn sàng. */
class KalarmApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        createNotificationChannels(this)
        initKoin(androidModule) { androidContext(this@KalarmApplication) }
    }
}
```

### `shared/src/iosMain/kotlin/com/king/kalarm/di/IosModule.kt`

```kotlin
package com.king.kalarm.di

import com.king.kalarm.core.data.createDatabase
import com.king.kalarm.core.data.createPreferences
import com.king.kalarm.features.alarm.domain.model.Alarm
import com.king.kalarm.features.alarm.domain.system.AlarmScheduler
import com.king.kalarm.features.auth.data.InMemoryTokenStore
import com.king.kalarm.features.auth.data.TokenStore
import com.king.kalarm.features.pomodoro.domain.model.PomodoroPhase
import com.king.kalarm.features.pomodoro.domain.model.PomodoroState
import com.king.kalarm.features.pomodoro.domain.system.PomodoroReminder
import org.koin.dsl.module

val iosModule = module {
    single { createDatabase() }
    single { createPreferences() }
    // shortcut: iOS chưa lưu phiên; làm bằng Keychain khi phát hành iOS.
    single<TokenStore> { InMemoryTokenStore() }
    single<AlarmScheduler> { UnsupportedAlarmScheduler() }
    single<PomodoroReminder> { SilentPomodoroReminder() }
}

// shortcut: iOS chưa có báo thức, màn hình sẽ hiện lời giải thích. Nâng cấp bằng AlarmKit (iOS 26+).
private class UnsupportedAlarmScheduler : AlarmScheduler {
    override val isSupported = false
    override fun schedule(alarm: Alarm) = Unit
    override fun cancel(id: Long) = Unit
}

// shortcut: iOS chỉ chuyển phiên khi app đang mở, không có thông báo. Nâng cấp bằng UNUserNotificationCenter.
private class SilentPomodoroReminder : PomodoroReminder {
    override fun update(state: PomodoroState) = Unit
    override fun notifyFinished(finished: PomodoroPhase, next: PomodoroPhase) = Unit
}
```
