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
    public PageResult<AccountRow> layDanhSach(NguoiDungStatus trangThai, int trang, int kichThuoc) {
        Map<String, Object> thamSo = Map.of("trangThai", trangThai.name(), "kichThuoc", kichThuoc,
                "viTriBatDau", (long) trang * kichThuoc);
        List<AccountRow> danhSach = jdbc.query("""
                SELECT u.ID, u.HO_TEN, u.SO_CCCD, u.SO_DIEN_THOAI, u.EMAIL, u.NGAY_TAO, u.TRANG_THAI,
                       (r.SO_CCCD IS NOT NULL) AS co_du_lieu_dan_cu
                  FROM NGUOI_DUNG u
                  LEFT JOIN CONG_DAN r ON r.SO_CCCD = u.SO_CCCD
                 WHERE u.VAI_TRO = 'CITIZEN' AND u.TRANG_THAI = :trangThai
                 ORDER BY u.NGAY_TAO ASC, u.ID
                 LIMIT :kichThuoc OFFSET :viTriBatDau""", thamSo, (rs, i) -> new AccountRow(
                layUuid(rs, "id"), rs.getString("ho_ten"), rs.getString("so_cccd"), rs.getString("so_dien_thoai"),
                rs.getString("email"), layThoiDiem(rs, "ngay_tao"), rs.getString("trang_thai"),
                rs.getBoolean("co_du_lieu_dan_cu")));
        Long tongSo = jdbc.queryForObject(
                "SELECT count(*) FROM NGUOI_DUNG WHERE VAI_TRO = 'CITIZEN' AND TRANG_THAI = :trangThai",
                thamSo, Long.class);
        return PageResult.tao(danhSach, trang, kichThuoc, tongSo == null ? 0 : tongSo);
    }

    private static Instant layThoiDiem(ResultSet rs, String tenCot) throws SQLException {
        Timestamp thoiDiem = rs.getTimestamp(tenCot);
        return thoiDiem == null ? null : thoiDiem.toInstant();
    }

    private static UUID layUuid(ResultSet rs, String tenCot) throws SQLException {
        return rs.getObject(tenCot, UUID.class);
    }
}
