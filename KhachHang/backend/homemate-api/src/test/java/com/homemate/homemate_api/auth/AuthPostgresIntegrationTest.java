package com.homemate.homemate_api.auth;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.security.SecureRandom;
import java.util.Base64;

import com.homemate.homemate_api.TestDatabaseSupport;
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
import org.springframework.transaction.annotation.Transactional;

/** These HTTP tests must only run against the isolated homemate_test database. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AuthPostgresIntegrationTest {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String SIGNING_KEY = randomSecret();
    private static final String DEV_KEY = randomSecret();

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        TestDatabaseSupport.configure(registry);
        registry.add("auth.signing-key", () -> SIGNING_KEY);
        registry.add("auth.dev-otp-key", () -> DEV_KEY);
    }

    @BeforeEach
    void verifyIsolatedDatabaseBeforeWrites() {
        TestDatabaseSupport.assertSafe(jdbc);
    }

    @Test
    void customerRegistrationLoginRefreshLogoutAndRole() throws Exception {
        String phone = freshPhone();
        mvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());

        long registrationId = requestOtp(phone, "DANG_KY");
        String registrationCode = devCode(registrationId);
        verifyOtp(phone, "DANG_KY", wrongCode(registrationCode)).andExpect(status().isBadRequest());
        MvcResult verified = verifyOtp(phone, "DANG_KY", registrationCode).andExpect(status().isOk()).andReturn();
        String proof = JsonPath.read(verified.getResponse().getContentAsString(), "$.bangChungDangKy");
        verifyOtp(phone, "DANG_KY", registrationCode).andExpect(status().isBadRequest());

        MvcResult registered = postJson("/api/auth/dang-ky", """
                {"soDienThoai":"%s","bangChungDangKy":"%s","hoTen":"Khách thử nghiệm","vaiTro":"KHACH"}
                """.formatted(phone, proof)).andExpect(status().isOk()).andReturn();
        String registrationAccess = JsonPath.read(registered.getResponse().getContentAsString(), "$.accessToken");
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + registrationAccess))
                .andExpect(status().isOk()).andExpect(jsonPath("$.vaiTro").value("KHACH"));
        postJson("/api/auth/yeu-cau-otp", otpRequest(phone, "DANG_KY", "KHACH"))
                .andExpect(status().isConflict());
        postJson("/api/auth/yeu-cau-otp", otpRequest(phone, "DANG_NHAP", "THO"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/tho/protected").header("Authorization", "Bearer " + registrationAccess))
                .andExpect(status().isForbidden());

        long loginId = requestOtp(phone, "DANG_NHAP");
        MvcResult loggedIn = verifyOtp(phone, "DANG_NHAP", devCode(loginId)).andExpect(status().isOk()).andReturn();
        String access = JsonPath.read(loggedIn.getResponse().getContentAsString(), "$.phien.accessToken");
        String refresh = JsonPath.read(loggedIn.getResponse().getContentAsString(), "$.phien.refreshToken");
        MvcResult renewed = postJson("/api/auth/lam-moi", "{\"refreshToken\":\"" + refresh + "\"}")
                .andExpect(status().isOk()).andReturn();
        String newAccess = JsonPath.read(renewed.getResponse().getContentAsString(), "$.accessToken");
        assertNotEquals(refresh, JsonPath.read(renewed.getResponse().getContentAsString(), "$.refreshToken"));
        postJson("/api/auth/lam-moi", "{\"refreshToken\":\"" + refresh + "\"}")
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + access)).andExpect(status().isOk());
        mvc.perform(post("/api/auth/dang-xuat").header("Authorization", "Bearer " + newAccess))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + newAccess))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void expiredAndExhaustedOtpAreRejected() throws Exception {
        String expiredPhone = freshPhone();
        long expiredId = requestOtp(expiredPhone, "DANG_KY");
        String expiredCode = devCode(expiredId);
        jdbc.update("update cong_viec.ma_xac_thuc_otp set ngay_tao=now()-interval '6 minutes', "
                + "ngay_het_han=now()-interval '1 second' where ma_otp=?", expiredId);
        verifyOtp(expiredPhone, "DANG_KY", expiredCode).andExpect(status().isBadRequest());

        String exhaustedPhone = freshPhone();
        long id = requestOtp(exhaustedPhone, "DANG_KY");
        String code = devCode(id);
        for (int i = 0; i < 5; i++) verifyOtp(exhaustedPhone, "DANG_KY", wrongCode(code))
                .andExpect(status().isBadRequest());
        verifyOtp(exhaustedPhone, "DANG_KY", code).andExpect(status().isBadRequest());
        Integer attempts = jdbc.queryForObject("select so_lan_nhap_sai from cong_viec.ma_xac_thuc_otp where ma_otp=?",
                Integer.class, id);
        org.junit.jupiter.api.Assertions.assertEquals(5, attempts);
    }

    @Test
    void resendLimitInvalidPhoneAndPublicCatalog() throws Exception {
        String phone = freshPhone();
        requestOtp(phone, "DANG_KY");
        postJson("/api/auth/yeu-cau-otp", otpRequest(phone, "DANG_KY", "KHACH"))
                .andExpect(status().isTooManyRequests());
        postJson("/api/auth/yeu-cau-otp", otpRequest("123", "DANG_KY", "KHACH"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/danh-muc")).andExpect(status().isOk());
        mvc.perform(get("/api/dich-vu/tim-kiem").param("q", "dien"))
                .andExpect(status().isOk());
    }

    @Test
    void hourlyPhoneRequestLimitIsEnforced() throws Exception {
        String phone = freshPhone();
        for (int i = 0; i < 5; i++) {
            long id = requestOtp(phone, "DANG_KY");
            jdbc.update("update cong_viec.ma_xac_thuc_otp set ngay_tao=now()-interval '2 minutes', "
                    + "ngay_het_han=now()+interval '3 minutes' where ma_otp=?", id);
        }
        postJson("/api/auth/yeu-cau-otp", otpRequest(phone, "DANG_KY", "KHACH"))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    void lockedCustomerCannotUseSession() throws Exception {
        String phone = freshPhone();
        long id = requestOtp(phone, "DANG_KY");
        String proof = JsonPath.read(verifyOtp(phone, "DANG_KY", devCode(id))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(), "$.bangChungDangKy");
        String access = JsonPath.read(postJson("/api/auth/dang-ky", """
                {"soDienThoai":"%s","bangChungDangKy":"%s","hoTen":"Khách thử nghiệm","vaiTro":"KHACH"}
                """.formatted(phone, proof)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString(), "$.accessToken");
        jdbc.update("update cong_viec.tai_khoan set trang_thai='BI_KHOA' where so_dien_thoai=?", phone);
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + access))
                .andExpect(status().isUnauthorized());
        postJson("/api/auth/yeu-cau-otp", otpRequest(phone, "DANG_NHAP", "KHACH"))
                .andExpect(status().isBadRequest());
    }

    private long requestOtp(String phone, String purpose) throws Exception {
        MvcResult result = postJson("/api/auth/yeu-cau-otp", otpRequest(phone, purpose, "KHACH"))
                .andExpect(status().isOk()).andReturn();
        return ((Number) JsonPath.read(result.getResponse().getContentAsString(), "$.maOtp")).longValue();
    }

    private String devCode(long id) throws Exception {
        MvcResult result = mvc.perform(get("/api/dev/otp/{id}", id)
                        .header("X-Dev-Otp-Key", DEV_KEY)
                        .with(request -> { request.setRemoteAddr("127.0.0.1"); return request; }))
                .andExpect(status().isOk()).andReturn();
        return JsonPath.read(result.getResponse().getContentAsString(), "$.otp");
    }

    private org.springframework.test.web.servlet.ResultActions verifyOtp(String phone, String purpose, String code) throws Exception {
        return postJson("/api/auth/xac-minh-otp", """
                {"soDienThoai":"%s","mucDich":"%s","vaiTro":"KHACH","otp":"%s"}
                """.formatted(phone, purpose, code));
    }

    private org.springframework.test.web.servlet.ResultActions postJson(String path, String json) throws Exception {
        return mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private static String otpRequest(String phone, String purpose, String role) {
        return """
                {"soDienThoai":"%s","mucDich":"%s","vaiTro":"%s"}
                """.formatted(phone, purpose, role);
    }

    private String freshPhone() {
        for (int i = 0; i < 20; i++) {
            String phone = "09" + "%08d".formatted(RANDOM.nextInt(100_000_000));
            Integer count = jdbc.queryForObject("select count(*) from cong_viec.tai_khoan "
                    + "where so_dien_thoai in (?,?)", Integer.class, phone, "+84" + phone.substring(1));
            Integer otpCount = jdbc.queryForObject("select count(*) from cong_viec.ma_xac_thuc_otp where so_dien_thoai=?",
                    Integer.class, phone);
            if (count == 0 && otpCount == 0) return phone;
        }
        throw new IllegalStateException("Không tìm được số điện thoại thử nghiệm chưa tồn tại");
    }

    private static String wrongCode(String correct) { return "000000".equals(correct) ? "111111" : "000000"; }

    private static String randomSecret() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
