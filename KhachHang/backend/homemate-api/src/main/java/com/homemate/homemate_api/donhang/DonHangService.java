package com.homemate.homemate_api.donhang;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DonHangService {
    private static final String UUID_PATTERN =
            "(?i)[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}";
    private final DonHangRepository repository;

    public DonHangService(DonHangRepository repository) { this.repository = repository; }

    @Transactional(readOnly = true)
    public DonHangRepository.Account requireCustomer(String customerId) {
        DonHangRepository.Account account = repository.findAccount(customerId);
        if (account == null || !"HOAT_DONG".equals(account.status()))
            throw new DonHangInputException(HttpStatus.UNAUTHORIZED, "Tài khoản không còn hoạt động");
        if (!"KHACH".equals(account.role()))
            throw new DonHangInputException(HttpStatus.FORBIDDEN, "Chỉ Khách hàng được xem đơn");
        return account;
    }

    @Transactional(readOnly = true)
    public java.util.List<DonHangResponse> myOrders(String customerId) {
        requireCustomer(customerId);
        return repository.findCustomerOrders(customerId);
    }

    @Transactional(readOnly = true)
    public DonHangDetailResponse myOrder(String customerId, String orderId) {
        requireCustomer(customerId);
        DonHangResponse order = repository.findCustomerOrder(customerId, orderId);
        if (order == null) throw new DonHangInputException(HttpStatus.NOT_FOUND, "Không tìm thấy đơn hàng");
        return new DonHangDetailResponse(order, repository.findOrderHistory(orderId));
    }

    @Transactional
    public DonHangDetailResponse cancel(String customerId, String orderId) {
        DonHangRepository.Account account = repository.lockAccount(customerId);
        if (account == null || !"HOAT_DONG".equals(account.status()))
            throw new DonHangInputException(HttpStatus.UNAUTHORIZED, "Tài khoản không còn hoạt động");
        if (!"KHACH".equals(account.role()))
            throw new DonHangInputException(HttpStatus.FORBIDDEN, "Chỉ Khách hàng được hủy đơn");
        DonHangResponse order = repository.findCustomerOrder(customerId, orderId);
        if (order == null) throw new DonHangInputException(HttpStatus.NOT_FOUND, "Không tìm thấy đơn hàng");
        if (!"CHO_NHAN".equals(order.trangThai()))
            throw new DonHangInputException(HttpStatus.CONFLICT, "Đơn không còn ở trạng thái chờ nhận");

        repository.setActor(customerId);
        if (!repository.cancelUnassigned(orderId, customerId))
            throw new DonHangInputException(HttpStatus.CONFLICT, "Đơn đã thay đổi trạng thái. Vui lòng tải lại");
        DonHangResponse saved = repository.findCustomerOrder(customerId, orderId);
        if (saved == null || !"DA_HUY".equals(saved.trangThai()))
            throw new IllegalStateException("Không thể xác nhận đơn đã hủy");
        return new DonHangDetailResponse(saved, repository.findOrderHistory(orderId));
    }

    @Transactional
    public Creation create(String customerId, TaoDonRequest raw) {
        TaoDonRequest request = normalize(raw);
        DonHangRepository.Account account = repository.lockAccount(customerId);
        if (account == null || !"HOAT_DONG".equals(account.status()))
            throw new DonHangInputException(HttpStatus.UNAUTHORIZED, "Tài khoản không còn hoạt động");
        if (!"KHACH".equals(account.role()))
            throw new DonHangInputException(HttpStatus.FORBIDDEN, "Chỉ Khách hàng được tạo đơn");

        DonHangResponse existing = repository.findByRequest(customerId, request.maYeuCau());
        if (existing != null) return replay(existing, request);

        if (request.gioHen() != null && !request.gioHen().toInstant().isAfter(Instant.now()))
            throw bad("Giờ hẹn phải ở tương lai");
        DonHangRepository.Service service = repository.lockService(request.maDichVu());
        if (service == null) throw new DonHangInputException(HttpStatus.NOT_FOUND, "Dịch vụ không tồn tại");
        if (!service.active() || !service.categoryActive())
            throw new DonHangInputException(HttpStatus.CONFLICT, "Dịch vụ hiện không thể đặt");
        Boolean regionActive = repository.lockRegion(request.maKhuVuc());
        if (regionActive == null) throw new DonHangInputException(HttpStatus.NOT_FOUND, "Khu vực không tồn tại");
        if (!regionActive) throw new DonHangInputException(HttpStatus.CONFLICT, "Khu vực chưa hoạt động");

        repository.setActor(customerId);
        for (int attempt = 0; attempt < 3; attempt++) {
            String orderId = "D" + UUID.randomUUID().toString().replace("-", "").substring(0, 23);
            if (repository.insert(orderId, customerId, request,
                    request.gioHen() == null ? null : request.gioHen().toInstant())) {
                DonHangResponse saved = repository.findByRequest(customerId, request.maYeuCau());
                if (saved == null) throw new IllegalStateException("Đơn đã lưu nhưng không thể đọc lại");
                return new Creation(saved, true);
            }
            existing = repository.findByRequest(customerId, request.maYeuCau());
            if (existing != null) return replay(existing, request);
        }
        throw new IllegalStateException("Không thể tạo mã đơn duy nhất");
    }

    private static Creation replay(DonHangResponse existing, TaoDonRequest request) {
        Instant appointment = request.gioHen() == null ? null : request.gioHen().toInstant();
        if (!existing.maDichVu().equals(request.maDichVu())
                || !existing.maKhuVuc().equals(request.maKhuVuc())
                || !existing.diaChiChiTiet().equals(request.diaChiChiTiet())
                || !existing.moTa().equals(request.moTa())
                || !existing.hinhThucDat().equals(request.hinhThucDat())
                || !Objects.equals(existing.gioHen(), appointment))
            throw new DonHangInputException(HttpStatus.CONFLICT, "Mã yêu cầu đã dùng cho nội dung đặt khác");
        return new Creation(existing, false);
    }

    private static TaoDonRequest normalize(TaoDonRequest raw) {
        if (raw == null) throw bad("Thiếu thông tin đặt dịch vụ");
        String requestId = required(raw.maYeuCau(), 36, "Mã yêu cầu");
        if (!requestId.matches(UUID_PATTERN)) throw bad("Mã yêu cầu phải là UUID hợp lệ");
        String service = required(raw.maDichVu(), 20, "Mã dịch vụ");
        String region = required(raw.maKhuVuc(), 20, "Mã khu vực");
        String address = required(raw.diaChiChiTiet(), 500, "Địa chỉ");
        String description = required(raw.moTa(), 2000, "Mô tả");
        String booking = raw.hinhThucDat() == null ? "DAT_NGAY" : raw.hinhThucDat().strip();
        if (!"DAT_NGAY".equals(booking) && !"HEN_GIO".equals(booking))
            throw bad("Hình thức đặt không hợp lệ");
        if ("HEN_GIO".equals(booking) && raw.gioHen() == null)
            throw bad("Cần nhập giờ hẹn");
        if ("DAT_NGAY".equals(booking) && raw.gioHen() != null)
            throw bad("Đặt ngay không có giờ hẹn");
        return new TaoDonRequest(UUID.fromString(requestId).toString(), service, region,
                address, description, booking, raw.gioHen());
    }

    private static String required(String value, int maxLength, String label) {
        String clean = value == null ? "" : value.strip();
        if (clean.isEmpty() || clean.length() > maxLength)
            throw bad(label + " phải có từ 1 đến " + maxLength + " ký tự");
        return clean;
    }

    private static DonHangInputException bad(String message) {
        return new DonHangInputException(HttpStatus.BAD_REQUEST, message);
    }

    public record Creation(DonHangResponse order, boolean created) { }
}
