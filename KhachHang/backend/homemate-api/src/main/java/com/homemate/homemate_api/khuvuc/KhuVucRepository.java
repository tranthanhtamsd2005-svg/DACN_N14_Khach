package com.homemate.homemate_api.khuvuc;

import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class KhuVucRepository {
    private static final String FIND_ACTIVE = """
            SELECT ma_khu_vuc, ten_khu_vuc
            FROM cong_viec.khu_vuc
            WHERE dang_hoat_dong = true
            ORDER BY ten_khu_vuc, ma_khu_vuc
            """;

    private final JdbcTemplate jdbc;

    public KhuVucRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<KhuVucResponse> findActive() {
        return jdbc.query(FIND_ACTIVE, (rs, row) -> new KhuVucResponse(
                rs.getString("ma_khu_vuc"), rs.getString("ten_khu_vuc")));
    }
}
