package com.homemate.homemate_api.dichvu;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class DichVuRepository {
    private static final String COLUMNS = """
            ma_dich_vu, ma_danh_muc, ten_danh_muc, ten_dich_vu, mo_ta,
            gia_thap_nhat, gia_cao_nhat, bao_hanh_gio, phan_anh_gio
            """;
    private static final String PRICE_NOTE = "Giá tham khảo; chi phí thực tế được xác nhận trước khi thực hiện.";

    // PostgreSQL translate() supports accent-insensitive matching without a database extension.
    private static final String ACCENTED =
            "àáạảãăằắặẳẵâầấậẩẫ"
            + "èéẹẻẽêềếệểễ"
            + "ìíịỉĩ"
            + "òóọỏõôồốộổỗơờớợởỡ"
            + "ùúụủũưừứựửữ"
            + "ỳýỵỷỹđ";
    private static final String UNACCENTED =
            "a".repeat(17) + "e".repeat(11) + "i".repeat(5)
            + "o".repeat(17) + "u".repeat(11) + "y".repeat(5) + "d";

    private final JdbcTemplate jdbcTemplate;

    public DichVuRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public boolean activeCategoryExists(String categoryCode) {
        Boolean exists = jdbcTemplate.queryForObject("""
                SELECT EXISTS (
                    SELECT 1 FROM cong_viec.danh_muc_dich_vu
                    WHERE ma_danh_muc = ? AND dang_hoat_dong = true
                )
                """, Boolean.class, categoryCode);
        return Boolean.TRUE.equals(exists);
    }

    public List<DichVuResponse> findByCategory(String categoryCode) {
        return jdbcTemplate.query("""
                SELECT %s FROM cong_viec.v_dich_vu_co_the_dat
                WHERE ma_danh_muc = ?
                ORDER BY ten_dich_vu, ma_dich_vu
                """.formatted(COLUMNS), DichVuRepository::mapRow, categoryCode);
    }

    public Optional<DichVuResponse> findByCode(String serviceCode) {
        return jdbcTemplate.query("""
                SELECT %s FROM cong_viec.v_dich_vu_co_the_dat
                WHERE ma_dich_vu = ?
                LIMIT 1
                """.formatted(COLUMNS), DichVuRepository::mapRow, serviceCode)
                .stream().findFirst();
    }

    public List<DichVuResponse> search(String normalizedKeyword, int limit) {
        return jdbcTemplate.query("""
                SELECT %s FROM cong_viec.v_dich_vu_co_the_dat
                WHERE strpos(translate(lower(ten_dich_vu), ?, ?), ?) > 0
                ORDER BY ten_dich_vu, ma_dich_vu
                LIMIT ?
                """.formatted(COLUMNS), DichVuRepository::mapRow,
                ACCENTED, UNACCENTED, normalizedKeyword, limit);
    }

    private static DichVuResponse mapRow(ResultSet rs, int rowNum) throws SQLException {
        return new DichVuResponse(
                rs.getString("ma_dich_vu"),
                rs.getString("ma_danh_muc"),
                rs.getString("ten_danh_muc"),
                rs.getString("ten_dich_vu"),
                rs.getString("mo_ta"),
                rs.getBigDecimal("gia_thap_nhat"),
                rs.getBigDecimal("gia_cao_nhat"),
                rs.getInt("bao_hanh_gio"),
                rs.getInt("phan_anh_gio"),
                PRICE_NOTE);
    }
}
