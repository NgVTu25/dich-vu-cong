/*
 * Duyệt tài khoản người dân (F-OFF-014): danh sách (DD-API-OFF-005), chi tiết (006 v0.3), duyệt/từ chối (007 v0.3)
 * và lọc tự động từ chối (011 v0.1).
 */
package vn.tthc.officer.service;

import java.sql.Timestamp;
import java.time.Clock;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.JsonNodeFactory;
import vn.tthc.officer.domain.NguoiDungStatus;
import vn.tthc.officer.security.CurrentUser;
import vn.tthc.officer.web.ApiException;
import vn.tthc.officer.web.DoiChieuDtos.Item;
import vn.tthc.officer.web.DoiChieuDtos.Summary;
import vn.tthc.officer.web.Params.PageResult;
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
    private final Clock clock;

    public TaiKhoanCongDanService(NamedParameterJdbcTemplate jdbc, KiemTraThongTinCoBan basicInfoCheck, Clock clock) {
        this.jdbc = jdbc;
        this.basicInfoCheck = basicInfoCheck;
        this.clock = clock;
    }

    @Transactional(readOnly = true, timeout = 5)
    public PageResult<AccountRow> list(NguoiDungStatus status, int page, int size) {
        Map<String, Object> p = Map.of("status", status.name(), "size", size, "offset", (long) page * size);
        List<AccountRow> items = jdbc.query("""
                SELECT u.ID, u.HO_TEN, u.SO_CCCD, u.SO_DIEN_THOAI, u.EMAIL, u.NGAY_TAO, u.TRANG_THAI,
                       (r.SO_CCCD IS NOT NULL) AS CO_TRONG_DAN_CU
                  FROM NGUOI_DUNG u
                  LEFT JOIN CONG_DAN r ON r.SO_CCCD = u.SO_CCCD
                 WHERE u.VAI_TRO = 'CITIZEN' AND u.TRANG_THAI = :status
                 ORDER BY u.NGAY_TAO ASC, u.ID
                 LIMIT :size OFFSET :offset""", p, (rs, i) -> new AccountRow(Rows.uuid(rs, "id"),
                rs.getString("ho_ten"), rs.getString("so_cccd"), rs.getString("so_dien_thoai"), rs.getString("email"),
                Rows.instant(rs, "ngay_tao"), rs.getString("trang_thai"), rs.getBoolean("co_trong_dan_cu")));
        Long total = jdbc.queryForObject("SELECT count(*) FROM NGUOI_DUNG WHERE VAI_TRO = 'CITIZEN' AND TRANG_THAI = :status",
                p, Long.class);
        return PageResult.of(items, page, size, total == null ? 0 : total);
    }

    @Transactional(readOnly = true, timeout = 5)
    public AccountDetail get(UUID id) {
        List<Account> accounts = jdbc.query("""
                SELECT u.*, rv.HO_TEN AS TEN_NGUOI_DUYET
                  FROM NGUOI_DUNG u LEFT JOIN NGUOI_DUNG rv ON rv.ID = u.ID_NGUOI_DUYET
                 WHERE u.ID = :id AND u.VAI_TRO = 'CITIZEN'""", Map.of("id", id), (rs, i) -> new Account(
                Rows.uuid(rs, "id"), rs.getString("ho_ten"), rs.getString("so_cccd"), rs.getString("so_dien_thoai"),
                rs.getString("email"), Rows.integer(rs, "ma_tinh"), rs.getString("ten_tinh"),
                Rows.integer(rs, "ma_xa"), rs.getString("ten_xa"), rs.getString("dia_chi_chi_tiet"),
                Rows.instant(rs, "ngay_tao"), rs.getString("trang_thai"), rs.getString("ten_nguoi_duyet"),
                Rows.instant(rs, "ngay_duyet"), rs.getString("ghi_chu_duyet")));
        if (accounts.isEmpty()) {
            throw ApiException.of(HttpStatus.NOT_FOUND, "MSG-E010", "tài khoản");
        }
        Account a = accounts.get(0);
        List<Map<String, Object>> regs = jdbc.queryForList("""
                SELECT r.*,
                       h.SO_CCCD_CHU_HO,
                       ch.HO_TEN AS HO_TEN_CHU_HO,
                       tv.QUAN_HE_VOI_CHU_HO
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
        Map<String, Object> rec = regs.isEmpty() ? null : regs.get(0);
        List<Item> items = items(a, rec);
        var basicCheck = basicInfoCheck.kiemTraTaiKhoan(a.citizenId(), a.fullName(), a.phone(), rec);
        return new AccountDetail(a, rec == null ? null : registry(rec), Summary.of(items), items,
                basicCheck.matched(), basicCheck.mismatches());
    }

    @Transactional(timeout = 5)
    public AccountDetail review(UUID id, String decision, String note, Map<String, String> fields) {
        String trimmed = note == null ? null : note.trim();
        if (!fields.isEmpty()) {
            throw ApiException.invalidFields(fields);
        }
        if ("APPROVE".equals(decision)) {
            verifyBasicInfoBeforeApprove(id);
        }
        String newStatus = "APPROVE".equals(decision) ? NguoiDungStatus.ACTIVE.name() : NguoiDungStatus.REJECTED.name();
        UUID by = CurrentUser.id();
        Timestamp now = Timestamp.from(clock.instant());
        Map<String, Object> p = new HashMap<>();
        p.put("newStatus", newStatus);
        p.put("userId", by);
        p.put("now", now);
        p.put("note", trimmed == null || trimmed.isEmpty() ? null : trimmed);
        p.put("id", id);
        int updated = jdbc.update("""
                UPDATE NGUOI_DUNG
                   SET TRANG_THAI = :newStatus, ID_NGUOI_DUYET = :userId, NGAY_DUYET = :now, GHI_CHU_DUYET = :note,
                       NGAY_SUA = :now, NGUOI_SUA = :userId
                 WHERE ID = :id AND VAI_TRO = 'CITIZEN' AND TRANG_THAI = 'PENDING'""", p);
        if (updated == 0) {
            boolean exists = !jdbc.queryForList("SELECT 1 FROM NGUOI_DUNG WHERE ID = :id AND VAI_TRO = 'CITIZEN'",
                    Map.of("id", id)).isEmpty();
            if (exists) {
                throw ApiException.of(HttpStatus.CONFLICT, "MSG-E019");
            }
            throw ApiException.of(HttpStatus.NOT_FOUND, "MSG-E010", "tài khoản");
        }
        log.info("account.reviewed id={} decision={} by={}", id, decision, by);
        return get(id);
    }

    @Transactional(timeout = 10)
    public AutoRejectAccountsResponse autoRejectMismatch() {
        List<Map<String, Object>> candidates = jdbc.queryForList("""
                SELECT ID, SO_CCCD, HO_TEN, SO_DIEN_THOAI
                  FROM NGUOI_DUNG
                 WHERE VAI_TRO = 'CITIZEN'
                   AND TRANG_THAI = 'PENDING'
                 ORDER BY NGAY_TAO ASC, ID ASC""", Map.of());

        UUID officerId = CurrentUser.id();
        Timestamp now = Timestamp.from(clock.instant());
        List<String> rejectedCitizenIds = new ArrayList<>();

        for (Map<String, Object> row : candidates) {
            String citizenId = (String) row.get("so_cccd");
            String fullName = (String) row.get("ho_ten");
            String phone = (String) row.get("so_dien_thoai");
            var check = basicInfoCheck.kiemTraTaiKhoan(citizenId, fullName, phone, null);
            if (check.matched()) {
                continue;
            }
            UUID accountId = (UUID) row.get("id");
            String reason = "Tự động từ chối do không khớp thông tin cơ bản: " + String.join(", ", check.mismatches());
            if (reason.length() > 500) {
                reason = reason.substring(0, 500);
            }
            int updated = jdbc.update("""
                    UPDATE NGUOI_DUNG
                       SET TRANG_THAI = 'REJECTED',
                           ID_NGUOI_DUYET = :officerId,
                           NGAY_DUYET = :now,
                           GHI_CHU_DUYET = :reason,
                           NGAY_SUA = :now,
                           NGUOI_SUA = :officerId
                     WHERE ID = :id
                       AND VAI_TRO = 'CITIZEN'
                       AND TRANG_THAI = 'PENDING'""",
                    Map.of("officerId", officerId, "now", now, "reason", reason, "id", accountId));
            if (updated > 0) {
                rejectedCitizenIds.add(citizenId != null ? citizenId : accountId.toString());
            }
        }

        log.info("account.auto_reject checked={} rejected={} by={}",
                candidates.size(), rejectedCitizenIds.size(), officerId);
        return new AutoRejectAccountsResponse(
                candidates.size(), rejectedCitizenIds.size(), List.copyOf(rejectedCitizenIds));
    }

    private void verifyBasicInfoBeforeApprove(UUID id) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT SO_CCCD, HO_TEN, SO_DIEN_THOAI, TRANG_THAI
                  FROM NGUOI_DUNG
                 WHERE ID = :id AND VAI_TRO = 'CITIZEN'""", Map.of("id", id));
        if (rows.isEmpty()) {
            throw ApiException.of(HttpStatus.NOT_FOUND, "MSG-E010", "tài khoản");
        }
        Map<String, Object> row = rows.get(0);
        if (!"PENDING".equals(row.get("trang_thai"))) {
            throw ApiException.of(HttpStatus.CONFLICT, "MSG-E019");
        }
        var check = basicInfoCheck.kiemTraTaiKhoan(
                (String) row.get("so_cccd"),
                (String) row.get("ho_ten"),
                (String) row.get("so_dien_thoai"),
                null);
        if (!check.matched()) {
            throw ApiException.of(HttpStatus.BAD_REQUEST, "MSG-E021", String.join(", ", check.mismatches()));
        }
    }

    private static List<Item> items(Account a, Map<String, Object> rec) {
        Map<String, Object[]> spec = new LinkedHashMap<>();
        spec.put("fullName", new Object[] {"Họ và tên", "ho_ten", "TEXT", a.fullName()});
        spec.put("phone", new Object[] {"Số điện thoại", "so_dien_thoai", "CODE", a.phone()});
        spec.put("email", new Object[] {"Email", "email", "TEXT", a.email()});
        spec.put("provinceCode", new Object[] {"Tỉnh/Thành phố", "ma_tinh_hien_tai", "CODE", a.provinceCode()});
        spec.put("wardCode", new Object[] {"Phường/Xã", "ma_xa_hien_tai", "CODE", a.wardCode()});
        spec.put("addressDetail", new Object[] {"Địa chỉ chi tiết", "dia_chi_hien_tai", "ADDRESS_TEXT",
                a.addressDetail()});
        List<Item> out = new ArrayList<>();
        spec.forEach((key, s) -> {
            String label = (String) s[0];
            String column = (String) s[1];
            String type = (String) s[2];
            JsonNode value = node(s[3]);
            String submitted = submittedDisplay(key, a, value, type);
            String result;
            String registry = null;
            if (GiaTriDanCu.isEmpty(value)) {
                result = "EMPTY";
            } else if (rec == null) {
                result = "NOT_FOUND";
            } else {
                registry = HienThiDanCu.registry(rec, column, type);
                result = GiaTriDanCu.same(type, value, rec.get(column)) ? "MATCH" : "MISMATCH";
            }
            out.add(new Item(SUBJECT, key, label, type, submitted, registry, result));
        });
        return out;
    }

    private static String submittedDisplay(String key, Account a, JsonNode value, String type) {
        if (GiaTriDanCu.isEmpty(value)) return null;
        return switch (key) {
            case "provinceCode" -> a.provinceCode() + (a.provinceName() == null ? "" : " – " + a.provinceName());
            case "wardCode" -> a.wardCode() + (a.wardName() == null ? "" : " – " + a.wardName());
            default -> HienThiDanCu.submitted(value, type);
        };
    }

    private static JsonNode node(Object v) {
        if (v == null) return JsonNodeFactory.instance.nullNode();
        if (v instanceof Integer i) return JsonNodeFactory.instance.numberNode(i);
        return JsonNodeFactory.instance.stringNode(v.toString());
    }

    private static Registry registry(Map<String, Object> r) {
        java.sql.Date dob = (java.sql.Date) r.get("ngay_sinh");
        return new Registry((String) r.get("so_cccd"), (String) r.get("ho_ten"),
                dob == null ? null : dob.toLocalDate(), (String) r.get("gioi_tinh"), (String) r.get("quoc_tich"),
                (String) r.get("dan_toc"), (String) r.get("que_quan"),
                (String) HienThiDanCu.column(r, "DIA_CHI_THUONG_TRU_DAY_DU"),
                (String) HienThiDanCu.column(r, "DIA_CHI_HIEN_TAI_DAY_DU"),
                (String) r.get("so_cccd_chu_ho"), (String) r.get("ho_ten_chu_ho"),
                (String) r.get("quan_he_voi_chu_ho"));
    }
}
