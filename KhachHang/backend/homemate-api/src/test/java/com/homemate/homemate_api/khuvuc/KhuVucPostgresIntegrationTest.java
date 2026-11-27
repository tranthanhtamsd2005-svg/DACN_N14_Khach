package com.homemate.homemate_api.khuvuc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.homemate.homemate_api.TestDatabaseSupport;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/** Fixture writes are allowed only on homemate_test and roll back after each test. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class KhuVucPostgresIntegrationTest {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String SIGNING_KEY = secret();
    private static final String DEV_KEY = secret();

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        TestDatabaseSupport.configure(registry);
        registry.add("auth.signing-key", () -> SIGNING_KEY);
        registry.add("auth.dev-otp-key", () -> DEV_KEY);
    }

    @BeforeEach
    void verifyIsolatedDatabaseBeforeWriting() {
        TestDatabaseSupport.assertSafe(jdbc);
        assertEquals("homemate_test", jdbc.queryForObject("SELECT current_database()", String.class));
        assertEquals("khu_vuc", jdbc.queryForObject(
                "SELECT relname FROM pg_class WHERE oid=to_regclass('cong_viec.khu_vuc')", String.class));
    }

    @Test
    void returnsOnlyActiveCodesAndNamesInStableOrderWithoutAuthentication() throws Exception {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        String firstCode = "R" + suffix + "A";
        String secondCode = "R" + suffix + "B";
        String hiddenCode = "R" + suffix + "X";
        String firstName = "Khu vực thử " + suffix + " A";
        String secondName = "Khu vực thử " + suffix + " B";
        jdbc.update("INSERT INTO cong_viec.khu_vuc(ma_khu_vuc,ten_khu_vuc,dang_hoat_dong) VALUES (?,?,true)",
                secondCode, secondName);
        jdbc.update("INSERT INTO cong_viec.khu_vuc(ma_khu_vuc,ten_khu_vuc,dang_hoat_dong) VALUES (?,?,true)",
                firstCode, firstName);
        jdbc.update("INSERT INTO cong_viec.khu_vuc(ma_khu_vuc,ten_khu_vuc,dang_hoat_dong) VALUES (?,?,false)",
                hiddenCode, "Khu vực thử " + suffix + " X");

        String body = mvc.perform(get("/api/khu-vuc"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        List<Map<String, Object>> regions = JsonPath.read(body, "$");
        int firstIndex = indexOf(regions, firstCode);
        int secondIndex = indexOf(regions, secondCode);
        assertTrue(firstIndex >= 0);
        assertTrue(secondIndex > firstIndex);
        assertEquals(Map.of("maKhuVuc", firstCode, "tenKhuVuc", firstName), regions.get(firstIndex));
        assertEquals(Map.of("maKhuVuc", secondCode, "tenKhuVuc", secondName), regions.get(secondIndex));
        assertFalse(regions.stream().anyMatch(row -> hiddenCode.equals(row.get("maKhuVuc"))));

        mvc.perform(get("/api/danh-muc")).andExpect(status().isOk());
        mvc.perform(get("/api/dich-vu/tim-kiem").param("q", "dich"))
                .andExpect(status().isOk());
    }

    @Test
    void emptyListIsHttp200WithJsonArray() throws Exception {
        jdbc.update("UPDATE cong_viec.khu_vuc SET dang_hoat_dong=false WHERE dang_hoat_dong=true");
        String body = mvc.perform(get("/api/khu-vuc"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertEquals("[]", body);
    }

    private static int indexOf(List<Map<String, Object>> regions, String code) {
        for (int i = 0; i < regions.size(); i++) {
            if (code.equals(regions.get(i).get("maKhuVuc"))) return i;
        }
        return -1;
    }

    private static String secret() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getEncoder().encodeToString(bytes);
    }
}
