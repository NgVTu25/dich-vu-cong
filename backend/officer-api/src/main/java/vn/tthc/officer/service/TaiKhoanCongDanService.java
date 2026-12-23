/** Nghiệp vụ duyệt tài khoản người dân (F-OFF-014): API-OFF-005, 006, 007, 011. */
package vn.tthc.officer.service;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.tthc.officer.domain.NguoiDungStatus;
import vn.tthc.officer.security.CurrentUser;
import vn.tthc.officer.web.ApiException;
import vn.tthc.officer.web.DoiChieuDtos.Item;
import vn.tthc.officer.web.DoiChieuDtos.Summary;
import vn.tthc.officer.web.PageResult;
import vn.tthc.officer.web.TaiKhoanCongDanDtos.Account;
import vn.tthc.officer.web.TaiKhoanCongDanDtos.AccountDetail;
import vn.tthc.officer.web.TaiKhoanCongDanDtos.AccountRow;
import vn.tthc.officer.web.TaiKhoanCongDanDtos.AutoRejectAccountsResponse;
import vn.tthc.officer.web.TaiKhoanCongDanDtos.Registry;

@Service
public class TaiKhoanCongDanService {

    private static final Logger log = LoggerFactory.getLogger(TaiKhoanCongDanService.class);
    private static final String SUBJECT = "TAI_KHOAN";

    private final NamedParameterJdbcTemplate jdbc;
    private final KiemTraThongTinCoBan basicInfoCheck;

    public TaiKhoanCongDanService(NamedParameterJdbcTemplate jdbc, KiemTraThongTinCoBan basicInfoCheck) {
        this.jdbc = jdbc;
        this.basicInfoCheck = basicInfoCheck;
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

    @Transactional(readOnly = true, timeout = 5)
    public AccountDetail get(UUID id) {
        List<Account> accounts = jdbc.query("""
                SELECT u.*, rv.HO_TEN AS TEN_NGUOI_DUYET
                  FROM NGUOI_DUNG u
                  LEFT JOIN NGUOI_DUNG rv ON rv.ID = u.ID_NGUOI_DUYET
                 WHERE u.ID = :id AND u.VAI_TRO = 'CITIZEN'""", Map.of("id", id), (rs, i) -> new Account(
                layUuid(rs, "id"), rs.getString("ho_ten"), rs.getString("so_cccd"), rs.getString("so_dien_thoai"),
                rs.getString("email"), integer(rs, "ma_tinh"), rs.getString("ten_tinh"),
                integer(rs, "ma_xa"), rs.getString("ten_xa"), rs.getString("dia_chi_chi_tiet"),
                layThoiDiem(rs, "ngay_tao"), rs.getString("trang_thai"), rs.getString("ten_nguoi_duyet"),
                layThoiDiem(rs, "ngay_duyet"), rs.getString("ghi_chu_duyet")));
        if (accounts.isEmpty()) {
            throw ApiException.tao(HttpStatus.NOT_FOUND, "MSG-E010", "tài khoản");
        }
        Account a = accounts.get(0);
        Map<String, Object> rec = null;
        if (a.citizenId() != null) {
            List<Map<String, Object>> regs = jdbc.queryForList("""
                    SELECT r.*,
                           h.SO_CCCD_CHU_HO,
                           ch.HO_TEN AS HO_TEN_CHU_HO,
                           CASE WHEN h.ID IS NOT NULL THEN tv.QUAN_HE_VOI_CHU_HO END AS QUAN_HE_VOI_CHU_HO
                      FROM CONG_DAN r
                      LEFT JOIN THANH_VIEN_HO tv
                        ON tv.SO_CCCD = r.SO_CCCD AND tv.DANG_CU_TRU = TRUE
                      LEFT JOIN HO_GIA_DINH h
                        ON h.ID = tv.ID_HO_GIA_DINH AND h.LOAI_HO = 'THUONG_TRU' AND h.TRANG_THAI = 'ACTIVE'
                      LEFT JOIN CONG_DAN ch
                        ON ch.SO_CCCD = h.SO_CCCD_CHU_HO
                     WHERE r.SO_CCCD = :citizenId
                     ORDER BY CASE WHEN h.ID IS NOT NULL THEN 0 ELSE 1 END, tv.NGAY_VAO_HO DESC
                     LIMIT 1""", Map.of("citizenId", a.citizenId()));
            if (!regs.isEmpty()) {
                rec = regs.get(0);
            }
        }
        List<Item> items = items(a, rec);
        var basicCheck = basicInfoCheck.kiemTraTaiKhoan(
                a.citizenId(), a.fullName(), a.phone(),
                rec == null ? null : (String) rec.get("so_cccd"),
                rec == null ? null : (String) rec.get("ho_ten"),
                rec == null ? null : (String) rec.get("so_dien_thoai"));
        return new AccountDetail(a, rec == null ? null : registry(rec), Summary.of(items), items,
                basicCheck.matched(), basicCheck.mismatches());
    }

    @Transactional(timeout = 5)
    public AccountDetail review(UUID id, String decision, String note) {
        AccountDetail detail = get(id);
        if (!NguoiDungStatus.PENDING.name().equals(detail.account().status())) {
            throw ApiException.tao(HttpStatus.CONFLICT, "MSG-E019");
        }
        boolean approve = "APPROVE".equals(decision);
        if (approve && !detail.basicInfoMatched()) {
            throw ApiException.tao(HttpStatus.BAD_REQUEST, "MSG-E021", String.join(", ", detail.basicInfoMismatches()));
        }
        UUID by = CurrentUser.layMaNguoiDung();
        Map<String, Object> p = new HashMap<>();
        p.put("newStatus", (approve ? NguoiDungStatus.ACTIVE : NguoiDungStatus.REJECTED).name());
        p.put("userId", by);
        p.put("now", Timestamp.from(Instant.now()));
        p.put("note", note == null || note.isBlank() ? null : note.trim());
        p.put("id", id);
        // Điều kiện PENDING chặn hai cán bộ xử lý cùng lúc.
        int updated = jdbc.update("""
                UPDATE NGUOI_DUNG
                   SET TRANG_THAI = :newStatus, ID_NGUOI_DUYET = :userId, NGAY_DUYET = :now, GHI_CHU_DUYET = :note,
                       NGAY_SUA = :now, NGUOI_SUA = :userId
                 WHERE ID = :id AND VAI_TRO = 'CITIZEN' AND TRANG_THAI = 'PENDING'""", p);
        if (updated == 0) {
            throw ApiException.tao(HttpStatus.CONFLICT, "MSG-E019");
        }
        log.info("account.reviewed id={} decision={} by={}", id, decision, by);
        return get(id);
    }

    @Transactional(timeout = 10)
    public AutoRejectAccountsResponse autoRejectMismatch() {
        // Khóa dòng để không ghi đè quyết định của cán bộ khác đang duyệt.
        List<Map<String, Object>> candidates = jdbc.queryForList("""
                SELECT u.ID, u.SO_CCCD, u.HO_TEN, u.SO_DIEN_THOAI,
                       r.SO_CCCD AS REG_CCCD, r.HO_TEN AS REG_HO_TEN, r.SO_DIEN_THOAI AS REG_SDT
                  FROM NGUOI_DUNG u
                  LEFT JOIN CONG_DAN r ON r.SO_CCCD = u.SO_CCCD
                 WHERE u.VAI_TRO = 'CITIZEN'
                   AND u.TRANG_THAI = 'PENDING'
                 ORDER BY u.NGAY_TAO ASC, u.ID ASC
                   FOR UPDATE OF u""", Map.of());

        UUID officerId = CurrentUser.layMaNguoiDung();
        Timestamp now = Timestamp.from(Instant.now());
        List<String> rejectedCitizenIds = new ArrayList<>();
        List<SqlParameterSource> updates = new ArrayList<>();
        for (Map<String, Object> row : candidates) {
            String citizenId = (String) row.get("so_cccd");
            var check = basicInfoCheck.kiemTraTaiKhoan(
                    citizenId, (String) row.get("ho_ten"), (String) row.get("so_dien_thoai"),
                    (String) row.get("reg_cccd"), (String) row.get("reg_ho_ten"), (String) row.get("reg_sdt"));
            if (check.matched()) {
                continue;
            }
            UUID accountId = (UUID) row.get("id");
            rejectedCitizenIds.add(citizenId != null ? citizenId : accountId.toString());
            updates.add(new MapSqlParameterSource(Map.of("officerId", officerId, "now", now, "id", accountId, "reason",
                    "Tự động từ chối do không khớp thông tin cơ bản: " + String.join(", ", check.mismatches()))));
        }
        jdbc.batchUpdate("""
                UPDATE NGUOI_DUNG
                   SET TRANG_THAI = 'REJECTED', ID_NGUOI_DUYET = :officerId, NGAY_DUYET = :now, GHI_CHU_DUYET = :reason,
                       NGAY_SUA = :now, NGUOI_SUA = :officerId
                 WHERE ID = :id""",
                updates.toArray(SqlParameterSource[]::new));

        log.info("account.auto_reject checked={} rejected={} by={}",
                candidates.size(), rejectedCitizenIds.size(), officerId);
        return new AutoRejectAccountsResponse(
                candidates.size(), rejectedCitizenIds.size(), rejectedCitizenIds);
    }

    private static List<Item> items(Account a, Map<String, Object> rec) {
        return List.of(
                item("fullName", "Họ và tên", "TEXT", a.fullName(), null, rec, "ho_ten", null),
                item("phone", "Số điện thoại", "CODE", a.phone(), null, rec, "so_dien_thoai", null),
                item("email", "Email", "TEXT", a.email(), null, rec, "email", null),
                item("provinceCode", "Tỉnh/Thành phố", "CODE", str(a.provinceCode()),
                        codeName(a.provinceCode(), a.provinceName()), rec, "ma_tinh_hien_tai",
                        rec == null ? null : codeName(rec.get("ma_tinh_hien_tai"), (String) rec.get("ten_tinh_hien_tai"))),
                item("wardCode", "Phường/Xã", "CODE", str(a.wardCode()),
                        codeName(a.wardCode(), a.wardName()), rec, "ma_xa_hien_tai",
                        rec == null ? null : codeName(rec.get("ma_xa_hien_tai"), (String) rec.get("ten_xa_hien_tai"))),
                item("addressDetail", "Địa chỉ chi tiết", "ADDRESS_TEXT", a.addressDetail(), null, rec,
                        "dia_chi_hien_tai", null));
    }

    private static Item item(String key, String label, String type, String submittedRaw, String submittedDisp,
                             Map<String, Object> rec, String regCol, String regDisp) {
        if (GiaTriDanCu.isEmpty(submittedRaw)) {
            return new Item(SUBJECT, key, label, type, null, null, "EMPTY");
        }
        String sub = submittedDisp != null ? submittedDisp : submittedRaw.trim();
        if (rec == null) {
            return new Item(SUBJECT, key, label, type, sub, null, "NOT_FOUND");
        }
        String regRaw = str(rec.get(regCol));
        String reg = regDisp != null ? regDisp : (GiaTriDanCu.isEmpty(regRaw) ? "—" : regRaw);
        String result = GiaTriDanCu.same(type, submittedRaw, regRaw) ? "MATCH" : "MISMATCH";
        return new Item(SUBJECT, key, label, type, sub, reg, result);
    }

    private static Registry registry(Map<String, Object> r) {
        java.sql.Date dob = (java.sql.Date) r.get("ngay_sinh");
        return new Registry(
                (String) r.get("so_cccd"), (String) r.get("ho_ten"),
                dob == null ? null : dob.toLocalDate(), (String) r.get("gioi_tinh"), (String) r.get("quoc_tich"),
                (String) r.get("dan_toc"), (String) r.get("que_quan"),
                fullAddress(r, "dia_chi_thuong_tru", "ten_xa_thuong_tru", "ten_tinh_thuong_tru"),
                fullAddress(r, "dia_chi_hien_tai", "ten_xa_hien_tai", "ten_tinh_hien_tai"),
                (String) r.get("so_cccd_chu_ho"), (String) r.get("ho_ten_chu_ho"),
                (String) r.get("quan_he_voi_chu_ho"));
    }

    private static String fullAddress(Map<String, Object> r, String detailCol, String wardCol, String provinceCol) {
        List<String> parts = new ArrayList<>(3);
        for (String col : List.of(detailCol, wardCol, provinceCol)) {
            String v = (String) r.get(col);
            if (v != null && !v.isBlank()) {
                parts.add(v.trim());
            }
        }
        return parts.isEmpty() ? null : String.join(", ", parts);
    }

    private static String codeName(Object code, String name) {
        if (code == null) return "—";
        return name == null || name.isBlank() ? code.toString() : code + " – " + name;
    }

    private static String str(Object v) {
        return v == null ? null : v.toString();
    }

    private static Instant layThoiDiem(ResultSet rs, String tenCot) throws SQLException {
        Timestamp thoiDiem = rs.getTimestamp(tenCot);
        return thoiDiem == null ? null : thoiDiem.toInstant();
    }

    private static UUID layUuid(ResultSet rs, String tenCot) throws SQLException {
        return rs.getObject(tenCot, UUID.class);
    }

    private static Integer integer(ResultSet rs, String col) throws SQLException {
        int v = rs.getInt(col);
        return rs.wasNull() ? null : v;
    }
}
