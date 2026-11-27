# API tạo đơn Khách hàng (PROMPT 09)

## Phạm vi và dữ liệu

`POST /api/don-hang` tạo đúng một đơn cho tài khoản `KHACH` đang hoạt động trong phiên Bearer. Backend lấy `ma_khach` từ phiên, không nhận mã khách, mã thợ, trạng thái hay giá từ Android. Đơn mới có `trang_thai = CHO_NHAN`, `ma_tho = NULL`. Giá tham khảo được trigger PostgreSQL chụp từ dịch vụ tại thời điểm tạo. Thao tác và lịch sử trạng thái cùng nằm trong một giao dịch.

Schema `cong_viec.don_hang` bắt buộc `ma_dich_vu`, `ma_khu_vuc`, `dia_chi_chi_tiet`, `mo_ta`. Trigger bắt buộc `ma_yeu_cau`; ràng buộc `UNIQUE(ma_khach, ma_yeu_cau)` chống tạo trùng. Dịch vụ, danh mục và khu vực phải đang hoạt động. API này chưa nhận ảnh sự cố; ảnh là chức năng tùy chọn của SRS cần luồng tải tệp riêng. API không phân phối hay gán thợ.

## Request

Header: `Authorization: Bearer <accessToken>`; `Content-Type: application/json`.

```json
{
  "maYeuCau": "e9d7b736-d4ae-4fe2-8661-ae7008a6d9e3",
  "maDichVu": "DV01",
  "maKhuVuc": "<mã khu vực đang hoạt động>",
  "diaChiChiTiet": "12 Đường A, Phường B",
  "moTa": "Ổ điện bị chập, cần kiểm tra",
  "hinhThucDat": "DAT_NGAY"
}
```

`maYeuCau` là UUID do Android tạo **một lần khi khách xác nhận**, lưu tạm cùng bản nháp và gửi lại nguyên giá trị khi thử lại sau lỗi mạng. Đơn mới khác cần UUID mới. `maDichVu` và `maKhuVuc` dài tối đa 20 ký tự; địa chỉ dài 1–500 ký tự, mô tả dài 1–2000 ký tự sau khi bỏ khoảng trắng đầu/cuối. Các mã phải tồn tại; không tự suy ra khu vực từ chuỗi địa chỉ. `hinhThucDat` có thể bỏ qua để mặc định `DAT_NGAY`.

Đặt lịch hẹn dùng `"hinhThucDat": "HEN_GIO"` và `"gioHen": "2026-12-01T09:00:00+07:00"`. Giờ hẹn phải ở tương lai. Đặt ngay không gửi `gioHen`.

## Response

- `201 Created`: đã lưu đơn mới.
- `200 OK`: gửi lại cùng `maYeuCau` và cùng nội dung; trả về đúng đơn đã tạo, kể cả khi dịch vụ sau đó đóng.

Body trả các trường: `maDon`, `maYeuCau`, `maDichVu`, `tenDichVu`, `maKhuVuc`, `diaChiChiTiet`, `moTa`, `hinhThucDat`, `gioHen`, `trangThai`, `giaThapNhatApDung`, `giaCaoNhatApDung`, `ngayTao`. Giá là khoảng **tham khảo**, không phải số tiền thanh toán. Chỉ hiển thị thành công sau HTTP 201 hoặc 200 với body hợp lệ.

## Lỗi

| HTTP | Trường hợp |
| --- | --- |
| 400 | UUID, địa chỉ, mô tả, hình thức đặt hoặc giờ hẹn không hợp lệ |
| 401 | Thiếu/sai/hết hạn token, phiên bị thu hồi hoặc tài khoản bị khóa |
| 403 | Tài khoản không có quyền `KHACH` |
| 404 | Mã dịch vụ hoặc khu vực không tồn tại |
| 409 | Dịch vụ/danh mục/khu vực không hoạt động; dùng lại `maYeuCau` cho nội dung khác |

Lỗi nghiệp vụ có body `{"loi":"..."}`. Phản hồi 401/403 của Spring Security có thể không có body JSON.

## Tích hợp Android ở PROMPT 10

1. Lấy mã dịch vụ từ API dịch vụ đang hoạt động và mã khu vực từ `GET /api/khu-vuc`. Chỉ gửi `maKhuVuc` có trong danh sách khu vực đang hoạt động.
2. Tạo UUID khi khách nhấn xác nhận và giữ UUID đó khi gửi lại cùng đơn. Không tạo UUID mới cho mỗi lần retry.
3. Gửi access token trong header Bearer; quản lý làm mới phiên bằng luồng xác thực hiện có.
4. Gửi `maDichVu`, `maKhuVuc`, địa chỉ, mô tả, hình thức và giờ hẹn nếu cần. Không gửi mã khách, mã thợ, trạng thái hoặc giá.
5. Với 201/200, dùng `maDon` và `trangThai` từ Backend để hiển thị xác nhận. Với lỗi mạng không rõ Backend đã lưu hay chưa, gửi lại **cùng UUID**.

Kiểm thử ghi database chỉ chạy trên `homemate_test` với `TEST_DB_USERNAME`/`TEST_DB_PASSWORD`. `DonHangPostgresIntegrationTest` kiểm tra `current_database()` trước khi tạo fixture và rollback sau mỗi bài. Không chạy `schema.sql`, `seed_dev.sql` hay migration.
