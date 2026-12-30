# Đăng ký, đăng nhập, lấy thông tin người dùng (server giả Ktor)

## Mục tiêu
Người dùng đăng ký, đăng nhập bằng email và mật khẩu, thấy tên và email ở màn Profile, và đăng xuất được. Mở lại app vẫn còn đăng nhập. Khi có back end, không phải sửa domain và UI.

Không làm: đăng nhập Google, quên mật khẩu, xác thực email, iOS (chỉ phần tối thiểu để còn biên dịch).

## Các cách đã cân nhắc
- **Ktor `MockEngine` (đã chọn):** có đủ JSON, mã lỗi, token; phải thêm thư viện.
- **Repository giả:** ít code, nhưng chưa có lớp mạng.
- **Firebase Auth:** đăng nhập thật, nhưng phụ thuộc Google.

## API giả định
| Đường dẫn | Gửi | Nhận | Lỗi |
|---|---|---|---|
| `POST /auth/register` | name, email, password | accessToken, refreshToken | 409 email đã dùng |
| `POST /auth/login` | email, password | accessToken, refreshToken | 401 sai thông tin |
| `POST /auth/refresh` | refreshToken | accessToken, refreshToken | 401 |
| `GET /me` | Bearer accessToken | id, name, email | 401 |

## Thiết kế
- **Thư mục:** `features/auth/{data,domain,ui}`, giống các feature hiện có. `ProfileScreen` chuyển từ `profile/presentation` sang `profile/ui`, giữ ảnh đại diện.
- **Thư viện:** Ktor client (core, content-negotiation, kotlinx-json, auth, mock) và plugin kotlinx.serialization.
- **Đổi sang server thật:** trong Koin thay `MockEngine` bằng engine `OkHttp`, đổi base URL, thêm quyền `INTERNET`, xóa file server giả. API thật phải khớp bảng trên.
- **Token:** access + refresh; plugin `Auth` của Ktor tự làm mới khi gặp 401. Mã hóa bằng khóa Android Keystore rồi lưu vào DataStore. Không lưu mật khẩu.
- **Điều hướng:** `App()` chọn màn theo trạng thái `Loading / LoggedOut / LoggedIn`. Không thêm thư viện điều hướng.
- **Nhập liệu:** email đúng dạng, mật khẩu từ 8 ký tự, xác nhận mật khẩu khớp. Nút bị khóa khi đang gửi.
- **Lỗi:** mất mạng thì giữ phiên và cho thử lại; làm mới token bị 401 thì đăng xuất.
- **Server giả:** có sẵn một tài khoản demo. Tài khoản đăng ký thêm chỉ nằm trong bộ nhớ, đóng app là mất, nhưng phiên đang đăng nhập vẫn dùng được.

## Giao diện
Logo, tiêu đề, form trong thẻ, một nút chính, liên kết đổi giữa đăng nhập và đăng ký. Hỗ trợ sáng và tối, bàn phím, tự điền, ẩn/hiện mật khẩu, trạng thái đang tải, lỗi theo ô và lỗi từ server.

## Kiểm tra
Test với `MockEngine`: đăng ký, đăng nhập, sai mật khẩu, email trùng, tự làm mới token, đăng xuất, kiểm tra nhập liệu.
