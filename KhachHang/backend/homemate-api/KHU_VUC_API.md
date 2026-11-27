# API danh sách khu vực (PROMPT 09B)

`GET /api/khu-vuc` là API công khai, không yêu cầu access token, dùng để chọn khu vực khi Khách hàng tạo đơn. Dữ liệu lấy từ `cong_viec.khu_vuc`; bảng hiện có `ma_khu_vuc`, `ten_khu_vuc` và `dang_hoat_dong`, không có phân cấp tỉnh/quận/phường.

Chỉ các dòng `dang_hoat_dong = true` được trả về. Kết quả là mảng JSON sắp xếp theo `ten_khu_vuc`, sau đó `ma_khu_vuc`. Mỗi phần tử chỉ gồm `maKhuVuc` và `tenKhuVuc`. Nếu không có khu vực hoạt động, API trả HTTP 200 và `[]`.

Ví dụ cấu trúc response (mã và tên thực tế phụ thuộc dữ liệu PostgreSQL):

```json
[
  {"maKhuVuc":"KV01","tenKhuVuc":"Khu vực A"}
]
```

Android hiển thị `tenKhuVuc`, gửi đúng `maKhuVuc` của lựa chọn vào `POST /api/don-hang`. Nếu mảng rỗng, chặn nút xác nhận và thông báo chưa có khu vực phục vụ. API tạo đơn vẫn kiểm tra lại `dang_hoat_dong` tại thời điểm lưu; dữ liệu danh sách có thể thay đổi sau khi tải.

Kiểm tra cục bộ khi Backend đang chạy: `Invoke-RestMethod -Uri 'http://127.0.0.1:8080/api/khu-vuc' -Method Get`. Không cần token. Dùng `http://10.0.2.2:8080/api/khu-vuc` chỉ trong Android Emulator Debug; bản phát hành cần HTTPS.

Bài `KhuVucPostgresIntegrationTest` dùng `homemate_test`, kiểm tra tên database trước mọi fixture, rollback sau mỗi bài; không chạy schema, seed hoặc migration. Các tài khoản/mã khu vực thật do người quản trị dữ liệu cung cấp; API không tự thêm khu vực.
