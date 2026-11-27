package com.homemate.homemate_api.auth;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class AuthRepository {
    private final JdbcTemplate jdbc;
    public AuthRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public void lockPhone(String phone) {
        jdbc.queryForList("select pg_advisory_xact_lock(hashtext(?))", phone);
    }

    public Account accountByPhone(String phone) {
        String international = "+84" + phone.substring(1);
        List<Account> matches = jdbc.query("select ma_tai_khoan, ho_ten, so_dien_thoai, vai_tro, trang_thai "
                + "from cong_viec.tai_khoan where so_dien_thoai in (?,?)",
                AuthRepository::account, phone, international);
        if (matches.size() > 1) throw new AuthUnavailableException("Số điện thoại có nhiều tài khoản; cần đối soát dữ liệu");
        return one(matches);
    }

    public Account accountById(String id) {
        return one(jdbc.query("select ma_tai_khoan, ho_ten, so_dien_thoai, vai_tro, trang_thai from cong_viec.tai_khoan where ma_tai_khoan=?",
                AuthRepository::account, id));
    }

    public int requestsSince(String phone, Instant since) {
        return jdbc.queryForObject("select count(*) from cong_viec.ma_xac_thuc_otp where so_dien_thoai=? and ngay_tao>=?",
                Integer.class, phone, java.sql.Timestamp.from(since));
    }

    public Otp latestOtp(String phone, String purpose) {
        return one(jdbc.query("select ma_otp, so_dien_thoai, muc_dich, gia_tri_bam, so_lan_nhap_sai, ngay_het_han, ngay_su_dung, ngay_tao "
                + "from cong_viec.ma_xac_thuc_otp where so_dien_thoai=? and muc_dich=? "
                + "order by ngay_tao desc, ma_otp desc limit 1 for update", AuthRepository::otp, phone, purpose));
    }

    public Otp otpById(long id) {
        return one(jdbc.query("select ma_otp, so_dien_thoai, muc_dich, gia_tri_bam, so_lan_nhap_sai, ngay_het_han, ngay_su_dung, ngay_tao "
                + "from cong_viec.ma_xac_thuc_otp where ma_otp=? for update", AuthRepository::otp, id));
    }

    public long insertOtp(String phone, String purpose, String hash, Instant now) {
        return jdbc.queryForObject("insert into cong_viec.ma_xac_thuc_otp "
                + "(so_dien_thoai,muc_dich,gia_tri_bam,ngay_tao,ngay_het_han) values (?,?,?,?,?) returning ma_otp",
                Long.class, phone, purpose, hash, java.sql.Timestamp.from(now), java.sql.Timestamp.from(now.plusSeconds(300)));
    }

    public void incrementWrong(long id) {
        jdbc.update("update cong_viec.ma_xac_thuc_otp set so_lan_nhap_sai=so_lan_nhap_sai+1 where ma_otp=?", id);
    }

    public void consumeOtp(long id, Instant now) {
        jdbc.update("update cong_viec.ma_xac_thuc_otp set ngay_su_dung=? where ma_otp=? and ngay_su_dung is null",
                java.sql.Timestamp.from(now), id);
    }

    public void insertCustomer(String id, String phone, String name) {
        jdbc.update("insert into cong_viec.tai_khoan "
                + "(ma_tai_khoan,ten_dang_nhap,vai_tro,ho_ten,so_dien_thoai,mat_khau_hash) "
                + "values (?,?,'KHACH',?,?,null)", id, phone, name, phone);
    }

    public long insertSession(String accountId, String refreshHash, Instant now, Instant expires) {
        return jdbc.queryForObject("insert into cong_viec.phien_dang_nhap "
                + "(ma_tai_khoan,ma_lam_moi_bam,ngay_tao,ngay_het_han) values (?,?,?,?) returning ma_phien",
                Long.class, accountId, refreshHash, java.sql.Timestamp.from(now), java.sql.Timestamp.from(expires));
    }

    public Session session(long id) {
        return one(jdbc.query("select ma_phien,ma_tai_khoan,ma_lam_moi_bam,ngay_het_han,ngay_thu_hoi "
                + "from cong_viec.phien_dang_nhap where ma_phien=?", AuthRepository::session, id));
    }

    public Session sessionByRefreshHash(String hash) {
        return one(jdbc.query("select ma_phien,ma_tai_khoan,ma_lam_moi_bam,ngay_het_han,ngay_thu_hoi "
                + "from cong_viec.phien_dang_nhap where ma_lam_moi_bam=? for update", AuthRepository::session, hash));
    }

    public boolean rotateSession(long id, String oldHash, String newHash) {
        return jdbc.update("update cong_viec.phien_dang_nhap set ma_lam_moi_bam=? where ma_phien=? "
                + "and ma_lam_moi_bam=? and ngay_thu_hoi is null", newHash, id, oldHash) == 1;
    }

    public void revokeSession(long id, Instant now) {
        jdbc.update("update cong_viec.phien_dang_nhap set ngay_thu_hoi=? where ma_phien=? and ngay_thu_hoi is null",
                java.sql.Timestamp.from(now), id);
    }

    private static Account account(ResultSet rs, int row) throws SQLException {
        return new Account(rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4), rs.getString(5));
    }
    private static Otp otp(ResultSet rs, int row) throws SQLException {
        return new Otp(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getString(4), rs.getInt(5),
                rs.getTimestamp(6).toInstant(), rs.getTimestamp(7) == null ? null : rs.getTimestamp(7).toInstant(),
                rs.getTimestamp(8).toInstant());
    }
    private static Session session(ResultSet rs, int row) throws SQLException {
        return new Session(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getTimestamp(4).toInstant(),
                rs.getTimestamp(5) == null ? null : rs.getTimestamp(5).toInstant());
    }
    private static <T> T one(List<T> rows) { return rows.isEmpty() ? null : rows.getFirst(); }

    public record Account(String id, String name, String phone, String role, String status) { }
    public record Otp(long id, String phone, String purpose, String hash, int wrongAttempts,
                      Instant expiresAt, Instant usedAt, Instant createdAt) { }
    public record Session(long id, String accountId, String refreshHash, Instant expiresAt, Instant revokedAt) { }
}
