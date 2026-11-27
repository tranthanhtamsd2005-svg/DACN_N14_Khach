package com.homemate.homemate_api.danhmuc;

import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class DanhMucRepository {

    private static final String FIND_MAIN_CATEGORIES = """
            SELECT ma_danh_muc, ten_danh_muc, so_dich_vu
            FROM cong_viec.v_danh_muc_chinh
            ORDER BY ten_danh_muc, ma_danh_muc
            LIMIT 15
            """;

    private final JdbcTemplate jdbcTemplate;

    public DanhMucRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<DanhMucResponse> findMainCategories() {
        return jdbcTemplate.query(FIND_MAIN_CATEGORIES, (rs, rowNum) ->
                new DanhMucResponse(
                        rs.getString("ma_danh_muc"),
                        rs.getString("ten_danh_muc"),
                        rs.getLong("so_dich_vu")));
    }
}
