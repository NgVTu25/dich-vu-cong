/** Nghiệp vụ duyệt tài khoản người dân (F-OFF-014): API-OFF-005. */
package vn.tthc.officer.service;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.tthc.officer.domain.NguoiDungStatus;
import vn.tthc.officer.web.PageResult;
import vn.tthc.officer.web.TaiKhoanCongDanDtos.AccountRow;

@Service
public class TaiKhoanCongDanService {

    private final NamedParameterJdbcTemplate jdbc;

    public TaiKhoanCongDanService(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true, timeout = 5)
    public PageResult<AccountRow> list(NguoiDungStatus status, int page, int size) {
        Map<String, Object> p = Map.of("status", status.name(), "size", size, "offset", (long) page * size);
        List<AccountRow> items = jdbc.query("""
                SELECT u.ID, u.HO_TEN, u.SO_CCCD, u.SO_DIEN_THOAI, u.EMAIL, u.NGAY_TAO, u.TRANG_THAI,
                       (r.SO_CCCD IS NOT NULL) AS in_registry
                  FROM NGUOI_DUNG u
                  LEFT JOIN CONG_DAN r ON r.SO_CCCD = u.SO_CCCD
                 WHERE u.VAI_TRO = 'CITIZEN' AND u.TRANG_THAI = :status
                 ORDER BY u.NGAY_TAO ASC, u.ID
                 LIMIT :size OFFSET :offset""", p, (rs, i) -> new AccountRow(
                uuid(rs, "id"), rs.getString("ho_ten"), rs.getString("so_cccd"), rs.getString("so_dien_thoai"),
                rs.getString("email"), instant(rs, "ngay_tao"), rs.getString("trang_thai"),
                rs.getBoolean("in_registry")));
        Long total = jdbc.queryForObject(
                "SELECT count(*) FROM NGUOI_DUNG WHERE VAI_TRO = 'CITIZEN' AND TRANG_THAI = :status",
                p, Long.class);
        return PageResult.of(items, page, size, total == null ? 0 : total);
    }

    private static Instant instant(ResultSet rs, String col) throws SQLException {
        Timestamp t = rs.getTimestamp(col);
        return t == null ? null : t.toInstant();
    }

    private static UUID uuid(ResultSet rs, String col) throws SQLException {
        return rs.getObject(col, UUID.class);
    }
}
