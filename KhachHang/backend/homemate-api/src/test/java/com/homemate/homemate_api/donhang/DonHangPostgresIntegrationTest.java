package com.homemate.homemate_api.donhang;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import tools.jackson.databind.ObjectMapper;
import com.homemate.homemate_api.TestDatabaseSupport;
import com.homemate.homemate_api.auth.AuthCrypto;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/** Every write is guarded by current_database() and rolled back after each test. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class DonHangPostgresIntegrationTest {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String SIGNING_KEY = secret();
    private static final String DEV_KEY = secret();

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired ObjectMapper json;
    @Autowired AuthCrypto crypto;

    private String categoryId;
    private String serviceId;
    private String regionId;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        TestDatabaseSupport.configure(registry);
        registry.add("auth.signing-key", () -> SIGNING_KEY);
        registry.add("auth.dev-otp-key", () -> DEV_KEY);
    }

    @BeforeEach
    void fixturesOnlyOnIsolatedDatabase() {
        TestDatabaseSupport.assertSafe(jdbc);
        assertEquals("homemate_test", jdbc.queryForObject("SELECT current_database()", String.class));
        assertEquals("don_hang", jdbc.queryForObject(
                "SELECT relname FROM pg_class WHERE oid=to_regclass('cong_viec.don_hang')", String.class));
        categoryId = id("C");
        serviceId = id("S");
        regionId = id("R");
        jdbc.update("INSERT INTO cong_viec.danh_muc_dich_vu(ma_danh_muc,ten_danh_muc,dang_hoat_dong) VALUES (?, ?, true)",
                categoryId, "Danh mục kiểm thử " + categoryId);
        jdbc.update("INSERT INTO cong_viec.dich_vu(ma_dich_vu,ma_danh_muc,ten_dich_vu,gia_thap_nhat,gia_cao_nhat,dang_hoat_dong) "
                        + "VALUES (?,?,?,120000.00,350000.00,true)",
                serviceId, categoryId, "Dịch vụ kiểm thử");
        jdbc.update("INSERT INTO cong_viec.khu_vuc(ma_khu_vuc,ten_khu_vuc,dang_hoat_dong) VALUES (?, ?, true)",
                regionId, "Khu vực kiểm thử");
    }

    @Test
    void createsOneOrderWithServerOwnedFieldsAndIdempotentRetry() throws Exception {
        Account customer = account("KHACH");
        String access = login(customer);
        String requestId = UUID.randomUUID().toString();
        Map<String, Object> payload = payload(requestId, serviceId, regionId, "12 Đường A", "Sửa ổ điện");
        payload.put("maKhach", "K_OTHER");
        payload.put("maTho", "T_OTHER");
        payload.put("trangThai", "HOAN_THANH");
        payload.put("giaThapNhatApDung", 1);
        MvcResult first = order(access, payload).andExpect(status().isCreated())
                .andExpect(jsonPath("$.trangThai").value("CHO_NHAN"))
                .andExpect(jsonPath("$.maDichVu").value(serviceId))
                .andReturn();
        String orderId = JsonPath.read(first.getResponse().getContentAsString(), "$.maDon");
        assertEquals(24, orderId.length());
        Map<String, Object> saved = jdbc.queryForMap("""
                SELECT ma_khach, ma_tho, trang_thai, ma_yeu_cau,
                       gia_thap_nhat_ap_dung, gia_cao_nhat_ap_dung
                FROM cong_viec.don_hang WHERE ma_don = ?
                """, orderId);
        assertEquals(customer.id(), saved.get("ma_khach"));
        assertNull(saved.get("ma_tho"));
        assertEquals("CHO_NHAN", saved.get("trang_thai"));
        assertEquals(requestId, saved.get("ma_yeu_cau"));
        assertEquals(new BigDecimal("120000.00"), saved.get("gia_thap_nhat_ap_dung"));
        assertEquals(new BigDecimal("350000.00"), saved.get("gia_cao_nhat_ap_dung"));
        assertEquals(1, jdbc.queryForObject("""
                SELECT count(*) FROM cong_viec.lich_su_trang_thai_don
                WHERE ma_don=? AND trang_thai_moi='CHO_NHAN' AND ma_nguoi_thuc_hien=?
                """, Integer.class, orderId, customer.id()));

        order(access, payload).andExpect(status().isOk()).andExpect(jsonPath("$.maDon").value(orderId));
        payload.put("moTa", "Yêu cầu khác");
        order(access, payload).andExpect(status().isConflict());
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM cong_viec.don_hang WHERE ma_khach=? AND ma_yeu_cau=?",
                Integer.class, customer.id(), requestId));
    }

    @Test
    void rejectsMissingInvalidExpiredWorkerAndLockedCredentials() throws Exception {
        Map<String, Object> payload = payload(UUID.randomUUID().toString(), serviceId, regionId, "12 Đường A", "Sửa ổ điện");
        mvc.perform(post("/api/don-hang").contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(payload)))
                .andExpect(status().isUnauthorized());
        order("bad-token", payload).andExpect(status().isUnauthorized());

        Account worker = account("THO");
        order(login(worker), payload).andExpect(status().isForbidden());

        Account customer = account("KHACH");
        String access = login(customer);
        var token = crypto.checkedAccess(access, Instant.now());
        String expired = crypto.signedAccess(token.sessionId(), customer.id(), Instant.now().minusSeconds(1));
        order(expired, payload).andExpect(status().isUnauthorized());
        jdbc.update("UPDATE cong_viec.tai_khoan SET trang_thai='BI_KHOA' WHERE ma_tai_khoan=?", customer.id());
        order(access, payload).andExpect(status().isUnauthorized());
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM cong_viec.don_hang WHERE ma_khach=?",
                Integer.class, customer.id()));
    }

    @Test
    void rejectsUnavailableServicesRegionsAndInvalidInput() throws Exception {
        Account customer = account("KHACH");
        String access = login(customer);
        Map<String, Object> payload = payload(UUID.randomUUID().toString(), "MISSING", regionId, "12 Đường A", "Sửa ổ điện");
        order(access, payload).andExpect(status().isNotFound());
        payload.put("maDichVu", serviceId);
        jdbc.update("UPDATE cong_viec.dich_vu SET dang_hoat_dong=false WHERE ma_dich_vu=?", serviceId);
        order(access, payload).andExpect(status().isConflict());
        jdbc.update("UPDATE cong_viec.dich_vu SET dang_hoat_dong=true WHERE ma_dich_vu=?", serviceId);
        jdbc.update("UPDATE cong_viec.danh_muc_dich_vu SET dang_hoat_dong=false WHERE ma_danh_muc=?", categoryId);
        order(access, payload).andExpect(status().isConflict());
        jdbc.update("UPDATE cong_viec.danh_muc_dich_vu SET dang_hoat_dong=true WHERE ma_danh_muc=?", categoryId);
        payload.put("maKhuVuc", "MISSING");
        order(access, payload).andExpect(status().isNotFound());
        payload.put("maKhuVuc", regionId);
        jdbc.update("UPDATE cong_viec.khu_vuc SET dang_hoat_dong=false WHERE ma_khu_vuc=?", regionId);
        order(access, payload).andExpect(status().isConflict());
        jdbc.update("UPDATE cong_viec.khu_vuc SET dang_hoat_dong=true WHERE ma_khu_vuc=?", regionId);
        payload.put("diaChiChiTiet", " ");
        order(access, payload).andExpect(status().isBadRequest());
        payload.put("diaChiChiTiet", "12 Đường A");
        payload.put("moTa", " ");
        order(access, payload).andExpect(status().isBadRequest());
        payload.put("moTa", "Sửa ổ điện");
        payload.put("maYeuCau", "not-uuid");
        order(access, payload).andExpect(status().isBadRequest());
        payload.put("maYeuCau", UUID.randomUUID().toString());
        payload.put("hinhThucDat", "HEN_GIO");
        order(access, payload).andExpect(status().isBadRequest());
        payload.put("gioHen", OffsetDateTime.now(ZoneOffset.UTC).minusMinutes(1).toString());
        order(access, payload).andExpect(status().isBadRequest());
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM cong_viec.don_hang WHERE ma_khach=?",
                Integer.class, customer.id()));
    }

    @Test
    void scheduledOrderAndExistingPublicApisStillWork() throws Exception {
        Account customer = account("KHACH");
        String access = login(customer);
        Map<String, Object> payload = payload(UUID.randomUUID().toString(), serviceId, regionId, "12 Đường A", "Sửa ổ điện");
        payload.put("hinhThucDat", "HEN_GIO");
        payload.put("gioHen", OffsetDateTime.now(ZoneOffset.UTC).plusDays(1).toString());
        order(access, payload).andExpect(status().isCreated())
                .andExpect(jsonPath("$.hinhThucDat").value("HEN_GIO"))
                .andExpect(jsonPath("$.gioHen").isNotEmpty());
        mvc.perform(get("/api/danh-muc")).andExpect(status().isOk());
        mvc.perform(get("/api/danh-muc/" + categoryId + "/dich-vu")).andExpect(status().isOk());
        mvc.perform(get("/api/dich-vu/" + serviceId)).andExpect(status().isOk());
    }

    @Test
    void customerReadsOnlyOwnOrdersAndHistory() throws Exception {
        Account a = account("KHACH");
        Account b = account("KHACH");
        String accessA = login(a);
        String accessB = login(b);
        mvc.perform(get("/api/don-hang/cua-toi").header("Authorization", "Bearer " + accessB))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        Map<String, Object> body = payload(UUID.randomUUID().toString(), serviceId, regionId, "12 Đường A", "Kiểm tra điện");
        MvcResult created = order(accessA, body).andExpect(status().isCreated()).andReturn();
        String id = JsonPath.read(created.getResponse().getContentAsString(), "$.maDon");
        mvc.perform(get("/api/don-hang/cua-toi").header("Authorization", "Bearer " + accessA))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].maDon").value(id));
        mvc.perform(get("/api/don-hang/cua-toi").header("Authorization", "Bearer " + accessB))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get("/api/don-hang/" + id).header("Authorization", "Bearer " + accessA))
                .andExpect(status().isOk()).andExpect(jsonPath("$.donHang.maDon").value(id))
                .andExpect(jsonPath("$.lichSuTrangThai[0].trangThaiMoi").value("CHO_NHAN"));
        mvc.perform(get("/api/don-hang/" + id).header("Authorization", "Bearer " + accessB))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.donHang").doesNotExist());
        mvc.perform(get("/api/don-hang/cua-toi")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/don-hang/" + id).header("Authorization", "Bearer invalid"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void customerCancelsOnlyOwnWaitingOrderWithOneHistoryEntry() throws Exception {
        Account owner = account("KHACH");
        Account other = account("KHACH");
        String ownerToken = login(owner);
        String otherToken = login(other);
        MvcResult created = order(ownerToken, payload(UUID.randomUUID().toString(), serviceId,
                regionId, "12 Đường A", "Kiểm tra điện"))
                .andExpect(status().isCreated()).andReturn();
        String id = JsonPath.read(created.getResponse().getContentAsString(), "$.maDon");

        mvc.perform(post("/api/don-hang/" + id + "/huy")
                .header("Authorization", "Bearer " + otherToken))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/don-hang/" + id + "/huy")
                .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.donHang.trangThai").value("DA_HUY"))
                .andExpect(jsonPath("$.lichSuTrangThai.length()").value(2));
        mvc.perform(post("/api/don-hang/" + id + "/huy")
                .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isConflict());

        Map<String, Object> row = jdbc.queryForMap("""
                SELECT trang_thai, ma_tho, ngay_huy, ly_do_huy
                FROM cong_viec.don_hang WHERE ma_don=?
                """, id);
        assertEquals("DA_HUY", row.get("trang_thai"));
        assertNull(row.get("ma_tho"));
        assertNotNull(row.get("ngay_huy"));
        assertEquals("Khách hủy khi chưa có thợ nhận", row.get("ly_do_huy"));
        assertEquals(1, jdbc.queryForObject("""
                SELECT count(*) FROM cong_viec.lich_su_trang_thai_don
                WHERE ma_don=? AND trang_thai_cu='CHO_NHAN' AND trang_thai_moi='DA_HUY'
                  AND ma_nguoi_thuc_hien=?
                """, Integer.class, id, owner.id()));
    }

    @Test
    void cancellationRejectsAcceptedWorkingAndCompletedOrders() throws Exception {
        Account customer = account("KHACH");
        Account worker = account("THO");
        String token = login(customer);
        jdbc.update("INSERT INTO cong_viec.ho_so_tho(ma_tho,trang_thai_duyet,trang_thai_san_sang) VALUES (?,'DA_DUYET',true)", worker.id());
        jdbc.update("INSERT INTO cong_viec.ky_nang_tho(ma_tho,ma_dich_vu) VALUES (?,?)", worker.id(), serviceId);
        jdbc.update("INSERT INTO cong_viec.tho_khu_vuc(ma_tho,ma_khu_vuc) VALUES (?,?)", worker.id(), regionId);

        for (String finalState : new String[]{"DA_NHAN", "DANG_LAM", "HOAN_THANH"}) {
            MvcResult created = order(token, payload(UUID.randomUUID().toString(), serviceId,
                    regionId, "12 Đường A", "Kiểm tra điện"))
                    .andExpect(status().isCreated()).andReturn();
            String id = JsonPath.read(created.getResponse().getContentAsString(), "$.maDon");
            assertTrue(jdbc.queryForObject("SELECT cong_viec.nhan_don(?,?)", Boolean.class, id, worker.id()));
            if (!"DA_NHAN".equals(finalState))
                assertTrue(jdbc.queryForObject("SELECT cong_viec.cap_nhat_trang_thai_cong_viec(?,?,'DANG_LAM')",
                        Boolean.class, id, worker.id()));
            if ("HOAN_THANH".equals(finalState))
                assertTrue(jdbc.queryForObject("SELECT cong_viec.cap_nhat_trang_thai_cong_viec(?,?,'HOAN_THANH')",
                        Boolean.class, id, worker.id()));
            mvc.perform(post("/api/don-hang/" + id + "/huy")
                    .header("Authorization", "Bearer " + token)).andExpect(status().isConflict());
            assertEquals(finalState, jdbc.queryForObject(
                    "SELECT trang_thai FROM cong_viec.don_hang WHERE ma_don=?", String.class, id));
            assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM cong_viec.lich_su_trang_thai_don "
                    + "WHERE ma_don=? AND trang_thai_moi='DA_HUY'", Integer.class, id));
        }
    }

    private Account account(String role) {
        String id = id("K");
        String phone;
        do { phone = "09" + String.format("%08d", RANDOM.nextInt(100_000_000)); }
        while (jdbc.queryForObject("SELECT count(*) FROM cong_viec.tai_khoan WHERE so_dien_thoai=?",
                Integer.class, phone) != 0);
        jdbc.update("""
                INSERT INTO cong_viec.tai_khoan
                    (ma_tai_khoan,ten_dang_nhap,vai_tro,ho_ten,so_dien_thoai)
                VALUES (?,?,?,?,?)
                """, id, phone, role, "Tài khoản kiểm thử", phone);
        return new Account(id, phone, role);
    }

    private String login(Account account) throws Exception {
        MvcResult requested = postJson("/api/auth/yeu-cau-otp", Map.of(
                "soDienThoai", account.phone(), "mucDich", "DANG_NHAP", "vaiTro", account.role()))
                .andExpect(status().isOk()).andReturn();
        Number otpId = JsonPath.read(requested.getResponse().getContentAsString(), "$.maOtp");
        MvcResult codeResult = mvc.perform(get("/api/dev/otp/" + otpId.longValue())
                        .header("X-Dev-Otp-Key", DEV_KEY)).andExpect(status().isOk()).andReturn();
        String code = JsonPath.read(codeResult.getResponse().getContentAsString(), "$.otp");
        MvcResult verified = postJson("/api/auth/xac-minh-otp", Map.of(
                "soDienThoai", account.phone(), "mucDich", "DANG_NHAP", "vaiTro", account.role(), "otp", code))
                .andExpect(status().isOk()).andReturn();
        return JsonPath.read(verified.getResponse().getContentAsString(), "$.phien.accessToken");
    }

    private ResultActions order(String token, Map<String, Object> body) throws Exception {
        return mvc.perform(post("/api/don-hang").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body)));
    }

    private ResultActions postJson(String path, Map<String, Object> body) throws Exception {
        return mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body)));
    }

    private static Map<String, Object> payload(String requestId, String service, String region,
                                                String address, String description) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("maYeuCau", requestId);
        body.put("maDichVu", service);
        body.put("maKhuVuc", region);
        body.put("diaChiChiTiet", address);
        body.put("moTa", description);
        return body;
    }

    private static String id(String prefix) { return prefix + UUID.randomUUID().toString().replace("-", "").substring(0, 15); }
    private static String secret() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getEncoder().encodeToString(bytes);
    }
    private record Account(String id, String phone, String role) { }
}
