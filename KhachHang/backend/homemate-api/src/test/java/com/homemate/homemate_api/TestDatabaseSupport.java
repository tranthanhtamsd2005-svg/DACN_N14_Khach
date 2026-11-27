package com.homemate.homemate_api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;

/** Test-only guard: never let database tests fall back to the development database. */
public final class TestDatabaseSupport {
    private TestDatabaseSupport() { }

    public static void configure(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> {
            String url = System.getenv().getOrDefault("TEST_DB_URL", "jdbc:postgresql://127.0.0.1:5432/homemate_test");
            if (!url.matches("(?i)^jdbc:postgresql://[^/?#]+/homemate_test(?:\\?[^#]*)?$"))
                throw new IllegalStateException("TEST_DB_URL phải trỏ chính xác đến database homemate_test");
            return url;
        });
        registry.add("spring.datasource.username", () -> required("TEST_DB_USERNAME"));
        registry.add("spring.datasource.password", () -> required("TEST_DB_PASSWORD"));
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "none");
        registry.add("spring.sql.init.mode", () -> "never");
    }

    public static void assertSafe(JdbcTemplate jdbc) {
        assertEquals("homemate_test", jdbc.queryForObject("select current_database()", String.class));
        assertNotNull(jdbc.queryForObject("select to_regclass('cong_viec.tai_khoan')", String.class));
        assertNotNull(jdbc.queryForObject("select to_regclass('cong_viec.ma_xac_thuc_otp')", String.class));
        assertNotNull(jdbc.queryForObject("select to_regclass('cong_viec.phien_dang_nhap')", String.class));
        assertNotNull(jdbc.queryForObject("select to_regclass('cong_viec.v_danh_muc_chinh')", String.class));
        assertNotNull(jdbc.queryForObject("select to_regclass('cong_viec.v_dich_vu_co_the_dat')", String.class));
    }

    private static String required(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank())
            throw new IllegalStateException(name + " chưa được đặt cho database thử nghiệm homemate_test");
        return value;
    }
}
