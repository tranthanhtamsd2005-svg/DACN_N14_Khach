# Xác thực HomeMate (Backend)

## Phạm vi

- Khách hàng: đăng ký và đăng nhập qua số điện thoại + OTP.
- Thợ: có thể đăng nhập bằng OTP nếu tài khoản `THO` đã tồn tại và đang hoạt động. Đăng ký/hồ sơ/duyệt Thợ thuộc phân hệ của thành viên khác; API đăng ký Thợ hiện từ chối.
- Admin/CSKH: không có luồng OTP trên Android. Đăng nhập web bằng email + mật khẩu chưa được triển khai.
- Không có nhà cung cấp SMS: profile mặc định từ chối gửi OTP với HTTP 503. Không có OTP cố định hoặc đăng nhập giả.

## Cấu hình

Đặt `DB_USERNAME`, `DB_PASSWORD` như README dự án. Đặt thêm `AUTH_SIGNING_KEY` là chuỗi bí mật ngẫu nhiên dài ít nhất 32 byte. Không lưu các giá trị này trong repository. Chạy HTTPS khi triển khai; HTTP chỉ dành cho môi trường phát triển cục bộ.

Trong profile `dev` hoặc `test`, đặt `DEV_OTP_KEY` là bí mật ngẫu nhiên khác, dài ít nhất 32 ký tự. Chạy với `SPRING_PROFILES_ACTIVE=dev`. Mã OTP chỉ có thể đọc tại `GET /api/dev/otp/{maOtp}` từ loopback (`127.0.0.1`/`::1`) với header `X-Dev-Otp-Key`. Endpoint này không tồn tại trong profile mặc định/production. Không dùng profile dev khi triển khai Internet.

`ProductionSmsOtpSender` hiện chỉ là điểm tích hợp và luôn từ chối. Khi nối nhà cung cấp SMS, thay phần này bằng adapter gửi thật, giữ nguyên `OtpSender`, và kiểm thử việc gửi thất bại. Trước khi bật SMS production trên nhiều instance, chuyển giới hạn theo IP sang kho chia sẻ (ví dụ Redis) và thêm giám sát chống lạm dụng. Giới hạn theo số điện thoại đã dùng bản ghi PostgreSQL.

## API

| Phương thức | Đường dẫn | Ghi chú |
| --- | --- | --- |
| POST | `/api/auth/yeu-cau-otp` | JSON `{ "soDienThoai": "0912345678", "mucDich": "DANG_NHAP", "vaiTro": "KHACH" }`; trả `maOtp` và `hetHanSauGiay`, không trả mã |
| POST | `/api/auth/xac-minh-otp` | Thêm trường `otp`; `DANG_NHAP` trả `phien`, `DANG_KY` trả `bangChungDangKy` |
| POST | `/api/auth/dang-ky` | JSON `{ "soDienThoai": "...", "bangChungDangKy": "...", "hoTen": "...", "vaiTro": "KHACH" }`; chỉ hỗ trợ Khách |
| POST | `/api/auth/lam-moi` | JSON `{ "refreshToken": "..." }`; xoay vòng refresh token |
| GET | `/api/auth/me` | Header `Authorization: Bearer <accessToken>`; vai trò lấy từ database |
| POST | `/api/auth/dang-xuat` | Header Bearer; thu hồi phiên hiện tại |

Số điện thoại đầu vào chấp nhận `0...` và `+84...`, được chuẩn hóa về `0...` cho OTP mới. Truy vấn tài khoản kiểm tra cả hai biểu diễn để tránh bỏ sót dữ liệu cũ. Nếu cùng một số có hai tài khoản ở hai biểu diễn, API từ chối và yêu cầu đối soát thủ công.

OTP 6 chữ số sinh bằng `SecureRandom`, lưu HMAC-SHA256 với khóa môi trường; hiệu lực 5 phút, tối đa 5 lần nhập sai, tối thiểu 60 giây giữa các lần gửi và tối đa 5 lần gửi theo số điện thoại trong một giờ. Kiểm tra/sử dụng OTP khóa bản ghi trong giao dịch. Bằng chứng đăng ký có chữ ký, gắn số điện thoại và bản ghi OTP, hết hạn sau 10 phút. Ràng buộc số điện thoại duy nhất trong database ngăn tạo tài khoản hai lần.

Access token có chữ ký HMAC và hạn 15 phút. Refresh token ngẫu nhiên, chỉ lưu bản băm, hạn phiên 30 ngày và xoay vòng khi làm mới. Mỗi yêu cầu được bảo vệ đọc lại phiên và trạng thái tài khoản từ database; đăng xuất hoặc khóa tài khoản vô hiệu hóa truy cập. `/api/tho/**` hiện bị chặn toàn bộ cho tới khi phân hệ Thợ hoàn tất kiểm tra điều kiện nghiệp vụ.

## Kiểm thử còn cần trên môi trường riêng

Unit/MVC test không ghi vào PostgreSQL. Ngày 22/11/2026, lệnh `mvnw.cmd clean package` chạy trong PowerShell đã cấu hình `TEST_DB_USERNAME`/`TEST_DB_PASSWORD` đạt **37/37 test**. Báo cáo Surefire xác nhận 5 bài `AuthPostgresIntegrationTest` và `HomemateApiApplicationTests.contextLoads` đều đạt trên `homemate_test`; bộ test kiểm tra tên database trước khi ghi và rollback sau mỗi bài. Các luồng được kiểm tra gồm gửi OTP qua kênh dev, mã sai/hết hạn/đã sử dụng, giới hạn gửi và nhập sai, đăng ký/đăng nhập Khách, phiên, làm mới, đăng xuất, tài khoản bị khóa, phân quyền và API danh mục/dịch vụ công khai. Chưa kiểm thử gửi SMS production hoặc xác minh đồng thời trên nhiều kết nối PostgreSQL; chưa có cấu hình lưu ảnh giấy tờ Thợ.

### Chuẩn bị `homemate_test` bằng pgAdmin 4 (người phát triển thực hiện)

1. Trong **Databases**, kiểm tra `homemate_test` đã tồn tại chưa. Chỉ tạo mới nếu chưa có. Tạo một **Login/Group Role** riêng có quyền đăng nhập, không cấp Superuser; đặt role đó làm Owner của database test.
2. Trong pgAdmin, tạo bản **Backup** từ database gốc với format **Custom**, chọn schema `cong_viec` và **Only schema**. Đặt file backup ngoài workspace. Không chọn dữ liệu mẫu.
3. Chọn đúng database **`homemate_test`** rồi **Restore** bản schema-only, để `Clean before restore` tắt và chọn `No owner`/`No privileges` nếu dùng role test. Không Restore vào `nen_tang_dich_vu_tien_ich`. Không chạy `schema.sql` hoặc `seed_dev.sql` trên database gốc.
4. Trong Query Tool của `homemate_test`, kiểm tra bằng truy vấn chỉ đọc:

   ```sql
   SELECT current_database();
   SELECT to_regclass('cong_viec.tai_khoan'),
          to_regclass('cong_viec.ma_xac_thuc_otp'),
          to_regclass('cong_viec.phien_dang_nhap');
   ```

5. Trong **cùng cửa sổ PowerShell** chạy Maven, đặt biến test mà không ghi mật khẩu vào source:

   ```powershell
   $env:TEST_DB_USERNAME = 'ten_role_test'
   $secureTestPassword = Read-Host 'Mat khau database test' -AsSecureString
   $env:TEST_DB_PASSWORD = [System.Net.NetworkCredential]::new('', $secureTestPassword).Password
   .\mvnw.cmd clean package
   ```

`HomemateApiApplicationTests` và `AuthPostgresIntegrationTest` ép URL về `jdbc:postgresql://127.0.0.1:5432/homemate_test` theo mặc định, kiểm tra tên database và schema trước khi chạy. Nếu PostgreSQL test dùng host/port khác, đặt `TEST_DB_URL` nhưng tên database ở cuối URL vẫn phải là `homemate_test`. Bài test tích hợp dùng giao dịch rollback; không nên cho các tiến trình khác dùng cùng database test trong lúc chạy.

### Chạy Backend Development cục bộ

File `application-dev.properties` hiện trỏ tới `homemate_test` và đọc `DB_USERNAME`/`DB_PASSWORD`. Sau khi chuẩn bị database test, trong PowerShell:

```powershell
$env:SPRING_PROFILES_ACTIVE = 'dev'
$env:DB_USERNAME = $env:TEST_DB_USERNAME
$env:DB_PASSWORD = $env:TEST_DB_PASSWORD
$env:AUTH_SIGNING_KEY = [Convert]::ToBase64String([Security.Cryptography.RandomNumberGenerator]::GetBytes(32))
$env:DEV_OTP_KEY = [Convert]::ToBase64String([Security.Cryptography.RandomNumberGenerator]::GetBytes(32))
.\mvnw.cmd spring-boot:run
```

Giữ khóa trong phiên PowerShell, không chép vào file hay log. `POST /api/auth/yeu-cau-otp` trả `maOtp` (ID thử thách, không phải mã bí mật). Từ chính máy Backend, dùng `GET /api/dev/otp/{maOtp}` với header `X-Dev-Otp-Key` lấy từ `$env:DEV_OTP_KEY` để kiểm tra. Endpoint đó chỉ có trong profile dev/test và chỉ nhận kết nối loopback.
