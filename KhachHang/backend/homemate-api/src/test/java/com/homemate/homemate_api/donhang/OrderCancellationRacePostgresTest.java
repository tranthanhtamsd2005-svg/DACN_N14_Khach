package com.homemate.homemate_api.donhang;

import static org.junit.jupiter.api.Assertions.*;
import java.sql.*;
import java.util.UUID;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;

/** Real PostgreSQL sessions; dedicated test database only. Fixtures are committed for
 * cross-connection visibility, then removed by their unique IDs in finally. */
class OrderCancellationRacePostgresTest {
    private Connection connect() throws SQLException {
        String url = System.getenv().getOrDefault("TEST_DB_URL", "jdbc:postgresql://127.0.0.1:5432/homemate_test");
        if (!url.matches("(?i)^jdbc:postgresql://[^/?#]+/homemate_test(?:\\?[^#]*)?$"))
            throw new IllegalStateException("TEST_DB_URL must point to homemate_test");
        String user = required("TEST_DB_USERNAME"), password = required("TEST_DB_PASSWORD");
        Connection c = DriverManager.getConnection(url, user, password);
        try {
            assertEquals("homemate_test", scalar(c, "select current_database()"));
            c.setAutoCommit(false);
            return c;
        } catch (Throwable error) { c.close(); throw error; }
    }
    private String required(String key) {
        String value = System.getenv(key);
        if (value == null || value.isBlank()) throw new IllegalStateException(key + " is required for homemate_test");
        return value;
    }
    @Test void cancellationAndAcceptanceHaveExactlyOneWinnerAcrossTwoConnections() throws Exception {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 14);
        String customer = "K" + suffix, worker = "T" + suffix, category = "C" + suffix;
        String service = "S" + suffix, region = "R" + suffix;
        try (Connection fixture = connect()) {
            try {
                execute(fixture, "INSERT INTO cong_viec.tai_khoan(ma_tai_khoan,ten_dang_nhap,vai_tro,ho_ten) VALUES (?,?,'KHACH','Khách kiểm thử')", customer, customer);
                execute(fixture, "INSERT INTO cong_viec.tai_khoan(ma_tai_khoan,ten_dang_nhap,vai_tro,ho_ten) VALUES (?,?,'THO','Thợ kiểm thử')", worker, worker);
                execute(fixture, "INSERT INTO cong_viec.danh_muc_dich_vu(ma_danh_muc,ten_danh_muc) VALUES (?,'Danh mục race test')", category);
                execute(fixture, "INSERT INTO cong_viec.dich_vu(ma_dich_vu,ma_danh_muc,ten_dich_vu,gia_thap_nhat,gia_cao_nhat) VALUES (?,?,'Dịch vụ race test',100000,200000)", service, category);
                execute(fixture, "INSERT INTO cong_viec.khu_vuc(ma_khu_vuc,ten_khu_vuc) VALUES (?,'Khu vực race test')", region);
                execute(fixture, "INSERT INTO cong_viec.ho_so_tho(ma_tho,trang_thai_duyet,trang_thai_san_sang) VALUES (?,'DA_DUYET',true)", worker);
                execute(fixture, "INSERT INTO cong_viec.ky_nang_tho(ma_tho,ma_dich_vu) VALUES (?,?)", worker, service);
                execute(fixture, "INSERT INTO cong_viec.tho_khu_vuc(ma_tho,ma_khu_vuc) VALUES (?,?)", worker, region);
                fixture.commit();
                for (int run = 0; run < 5; run++) {
                    String order = "D" + suffix + run;
                    execute(fixture, "INSERT INTO cong_viec.don_hang(ma_don,ma_khach,ma_dich_vu,ma_khu_vuc,ma_yeu_cau,dia_chi_chi_tiet,mo_ta) VALUES (?,?,?,?,?,'Địa chỉ kiểm thử','Tranh chấp hủy và nhận')",
                            order, customer, service, region, UUID.randomUUID().toString());
                    fixture.commit();
                    ExecutorService pool = Executors.newFixedThreadPool(2);
                    CyclicBarrier start = new CyclicBarrier(2);
                    try {
                        Future<Outcome> cancel = pool.submit(() -> transition(order, customer, true, start));
                        Future<Outcome> accept = pool.submit(() -> transition(order, worker, false, start));
                        Outcome cancelled = cancel.get(20, TimeUnit.SECONDS);
                        Outcome accepted = accept.get(20, TimeUnit.SECONDS);
                        assertNotEquals(cancelled.pid(), accepted.pid(), "Must use two actual PostgreSQL connections");
                        assertTrue(cancelled.changed() ^ accepted.changed(), "Exactly one transition succeeds");
                        String expected = cancelled.changed() ? "DA_HUY" : "DA_NHAN";
                        assertEquals(expected, scalar(fixture, "SELECT trang_thai FROM cong_viec.don_hang WHERE ma_don=?", order));
                        assertEquals(cancelled.changed() ? null : worker, scalar(fixture, "SELECT ma_tho FROM cong_viec.don_hang WHERE ma_don=?", order));
                        assertEquals(1L, ((Number)scalar(fixture, "SELECT count(*) FROM cong_viec.lich_su_trang_thai_don WHERE ma_don=? AND trang_thai_cu='CHO_NHAN'", order)).longValue());
                        assertEquals(cancelled.changed() ? customer : worker, scalar(fixture,
                                "SELECT ma_nguoi_thuc_hien FROM cong_viec.lich_su_trang_thai_don WHERE ma_don=? AND trang_thai_cu='CHO_NHAN'", order));
                        if (cancelled.changed()) assertNotNull(scalar(fixture, "SELECT ngay_huy FROM cong_viec.don_hang WHERE ma_don=?", order));
                        assertEquals(false, scalar(fixture, "SELECT cong_viec.huy_don_chua_nhan(?,?)", order, customer));
                        assertEquals(0L, ((Number)scalar(fixture, "SELECT count(*) FROM cong_viec.danh_sach_don_cho(?) WHERE ma_don=?", worker, order)).longValue());
                        fixture.commit();
                    } finally {
                        pool.shutdownNow();
                        assertTrue(pool.awaitTermination(15, TimeUnit.SECONDS), "Workers must end before fixture cleanup");
                    }
                }
            } finally {
                fixture.rollback();
                // Delete only the fixture IDs owned by this test; never truncate or change schema.
                execute(fixture, "DELETE FROM cong_viec.lich_su_trang_thai_don WHERE ma_don IN (SELECT ma_don FROM cong_viec.don_hang WHERE ma_khach=?)", customer);
                execute(fixture, "DELETE FROM cong_viec.don_hang WHERE ma_khach=?", customer);
                execute(fixture, "DELETE FROM cong_viec.ky_nang_tho WHERE ma_tho=?", worker);
                execute(fixture, "DELETE FROM cong_viec.tho_khu_vuc WHERE ma_tho=?", worker);
                execute(fixture, "DELETE FROM cong_viec.ho_so_tho WHERE ma_tho=?", worker);
                execute(fixture, "DELETE FROM cong_viec.tai_khoan WHERE ma_tai_khoan IN (?,?)", customer, worker);
                execute(fixture, "DELETE FROM cong_viec.dich_vu WHERE ma_dich_vu=?", service);
                execute(fixture, "DELETE FROM cong_viec.danh_muc_dich_vu WHERE ma_danh_muc=?", category);
                execute(fixture, "DELETE FROM cong_viec.khu_vuc WHERE ma_khu_vuc=?", region);
                fixture.commit();
            }
        }
    }
    private Outcome transition(String order, String actor, boolean cancel, CyclicBarrier start) throws Exception {
        try (Connection c = connect()) {
            int pid = ((Number)scalar(c, "SELECT pg_backend_pid()")).intValue();
            scalar(c, "SELECT set_config('app.ma_nguoi_thao_tac', ?, true)", actor);
            start.await(10, TimeUnit.SECONDS);
            boolean changed = (Boolean)scalar(c, cancel ? "SELECT cong_viec.huy_don_chua_nhan(?,?)"
                    : "SELECT cong_viec.nhan_don(?,?)", order, actor);
            c.commit();
            return new Outcome(pid, changed);
        }
    }
    private static PreparedStatement statement(Connection c, String sql, Object... args) throws SQLException {
        PreparedStatement s = c.prepareStatement(sql);
        s.setQueryTimeout(10);
        for (int i = 0; i < args.length; i++) s.setObject(i + 1, args[i]);
        return s;
    }
    private static Object scalar(Connection c, String sql, Object... args) throws SQLException {
        try (PreparedStatement s = statement(c, sql, args); ResultSet r = s.executeQuery()) {
            assertTrue(r.next()); return r.getObject(1);
        }
    }
    private static void execute(Connection c, String sql, Object... args) throws SQLException {
        try (PreparedStatement s = statement(c, sql, args)) { s.executeUpdate(); }
    }
    private record Outcome(int pid, boolean changed) {}
}
