package com.homemate.homemate_api.donhang;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class DonHangRepository {
    private final JdbcTemplate jdbc;

    public DonHangRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public Account lockAccount(String customerId) {
        return one(jdbc.query("""
                SELECT vai_tro, trang_thai FROM cong_viec.tai_khoan
                WHERE ma_tai_khoan = ? FOR SHARE
                """, (rs, row) -> new Account(rs.getString(1), rs.getString(2)), customerId));
    }

    public Account findAccount(String customerId) {
        return one(jdbc.query("SELECT vai_tro, trang_thai FROM cong_viec.tai_khoan WHERE ma_tai_khoan = ?",
                (rs, row) -> new Account(rs.getString(1), rs.getString(2)), customerId));
    }

    public Service lockService(String code) {
        return one(jdbc.query("""
                SELECT d.ten_dich_vu, d.dang_hoat_dong, c.dang_hoat_dong
                FROM cong_viec.dich_vu d
                JOIN cong_viec.danh_muc_dich_vu c ON c.ma_danh_muc = d.ma_danh_muc
                WHERE d.ma_dich_vu = ? FOR SHARE OF d, c
                """, (rs, row) -> new Service(rs.getString(1), rs.getBoolean(2), rs.getBoolean(3)), code));
    }

    public Boolean lockRegion(String code) {
        return one(jdbc.query("""
                SELECT dang_hoat_dong FROM cong_viec.khu_vuc
                WHERE ma_khu_vuc = ? FOR SHARE
                """, (rs, row) -> rs.getBoolean(1), code));
    }

    public DonHangResponse findByRequest(String customerId, String requestId) {
        return one(jdbc.query("""
                SELECT dh.ma_don, dh.ma_yeu_cau, dh.ma_dich_vu, dv.ten_dich_vu,
                       dh.ma_khu_vuc, dh.dia_chi_chi_tiet, dh.mo_ta, dh.hinh_thuc_dat,
                       dh.gio_hen, dh.trang_thai, dh.gia_thap_nhat_ap_dung,
                       dh.gia_cao_nhat_ap_dung, dh.ngay_tao
                FROM cong_viec.don_hang dh
                JOIN cong_viec.dich_vu dv ON dv.ma_dich_vu = dh.ma_dich_vu
                WHERE dh.ma_khach = ? AND dh.ma_yeu_cau = ?
                """, DonHangRepository::order, customerId, requestId));
    }

    public List<DonHangResponse> findCustomerOrders(String customerId) {
        return jdbc.query("""
                SELECT dh.ma_don, dh.ma_yeu_cau, dh.ma_dich_vu, dv.ten_dich_vu,
                       dh.ma_khu_vuc, dh.dia_chi_chi_tiet, dh.mo_ta, dh.hinh_thuc_dat,
                       dh.gio_hen, dh.trang_thai, dh.gia_thap_nhat_ap_dung,
                       dh.gia_cao_nhat_ap_dung, dh.ngay_tao
                FROM cong_viec.don_hang dh
                JOIN cong_viec.dich_vu dv ON dv.ma_dich_vu = dh.ma_dich_vu
                WHERE dh.ma_khach = ? ORDER BY dh.ngay_tao DESC, dh.ma_don DESC
                """, DonHangRepository::order, customerId);
    }

    public DonHangResponse findCustomerOrder(String customerId, String orderId) {
        return one(jdbc.query("""
                SELECT dh.ma_don, dh.ma_yeu_cau, dh.ma_dich_vu, dv.ten_dich_vu,
                       dh.ma_khu_vuc, dh.dia_chi_chi_tiet, dh.mo_ta, dh.hinh_thuc_dat,
                       dh.gio_hen, dh.trang_thai, dh.gia_thap_nhat_ap_dung,
                       dh.gia_cao_nhat_ap_dung, dh.ngay_tao
                FROM cong_viec.don_hang dh
                JOIN cong_viec.dich_vu dv ON dv.ma_dich_vu = dh.ma_dich_vu
                WHERE dh.ma_khach = ? AND dh.ma_don = ?
                """, DonHangRepository::order, customerId, orderId));
    }

    public List<StatusChange> findOrderHistory(String orderId) {
        return jdbc.query("""
                SELECT trang_thai_cu, trang_thai_moi, ngay_thay_doi, ghi_chu
                FROM cong_viec.lich_su_trang_thai_don WHERE ma_don = ?
                ORDER BY ngay_thay_doi, ma_lich_su
                """, (rs, row) -> new StatusChange(rs.getString(1), rs.getString(2),
                rs.getTimestamp(3).toInstant(), rs.getString(4)), orderId);
    }

    public boolean insert(String orderId, String customerId, TaoDonRequest request, Instant appointment) {
        return !jdbc.query("""
                INSERT INTO cong_viec.don_hang
                    (ma_don, ma_khach, ma_dich_vu, ma_khu_vuc, ma_yeu_cau,
                     dia_chi_chi_tiet, mo_ta, hinh_thuc_dat, gio_hen, trang_thai)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, 'CHO_NHAN')
                ON CONFLICT DO NOTHING RETURNING ma_don
                """, (rs, row) -> rs.getString(1), orderId, customerId,
                request.maDichVu(), request.maKhuVuc(), request.maYeuCau(),
                request.diaChiChiTiet(), request.moTa(), request.hinhThucDat(),
                appointment == null ? null : Timestamp.from(appointment)).isEmpty();
    }

    public void setActor(String customerId) {
        jdbc.queryForObject("SELECT set_config('app.ma_nguoi_thao_tac', ?, true)", String.class, customerId);
    }

    public boolean cancelUnassigned(String orderId, String customerId) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT cong_viec.huy_don_chua_nhan(?, ?)", Boolean.class, orderId, customerId));
    }

    private static DonHangResponse order(ResultSet rs, int row) throws SQLException {
        Timestamp appointment = rs.getTimestamp(9);
        return new DonHangResponse(rs.getString(1), rs.getString(2), rs.getString(3),
                rs.getString(4), rs.getString(5), rs.getString(6), rs.getString(7),
                rs.getString(8), appointment == null ? null : appointment.toInstant(),
                rs.getString(10), rs.getBigDecimal(11), rs.getBigDecimal(12),
                rs.getTimestamp(13).toInstant());
    }

    private static <T> T one(List<T> rows) { return rows.isEmpty() ? null : rows.getFirst(); }

    public record Account(String role, String status) { }
    public record Service(String name, boolean active, boolean categoryActive) { }
    public record StatusChange(String trangThaiCu, String trangThaiMoi, Instant ngayThayDoi, String ghiChu) { }
}
