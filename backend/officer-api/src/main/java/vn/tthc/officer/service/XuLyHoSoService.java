/*
 * Xử lý nghiệp vụ hồ sơ phía cán bộ: tiếp nhận (DD-API-OFF-008), ra quyết định (DD-API-OFF-009) và lọc tự động từ
 * chối hồ sơ không khớp thông tin cơ bản (DD-API-OFF-010).
 */
package vn.tthc.officer.service;

import java.sql.Timestamp;
import java.time.Clock;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.tthc.officer.domain.HoSoStatus;
import vn.tthc.officer.security.CurrentUser;
import vn.tthc.officer.web.ApiException;
import vn.tthc.officer.web.HoSoDtos.ApplicationDetail;
import vn.tthc.officer.web.HoSoDtos.AutoRejectApplicationsResponse;

@Service
public class XuLyHoSoService {

    private static final Logger log = LoggerFactory.getLogger(XuLyHoSoService.class);

    private static final Map<String, HoSoStatus> DECISION_STATUS = Map.of(
            "APPROVE", HoSoStatus.APPROVED,
            "REJECT", HoSoStatus.REJECTED,
            "REQUEST_SUPPLEMENT", HoSoStatus.NEED_SUPPLEMENT);

    private final NamedParameterJdbcTemplate jdbc;
    private final TraCuuHoSoService queries;
    private final KiemTraThongTinCoBan basicInfoCheck;
    private final Clock clock;

    public XuLyHoSoService(NamedParameterJdbcTemplate jdbc, TraCuuHoSoService queries,
                           KiemTraThongTinCoBan basicInfoCheck, Clock clock) {
        this.jdbc = jdbc;
        this.queries = queries;
        this.basicInfoCheck = basicInfoCheck;
        this.clock = clock;
    }

    @Transactional(timeout = 5)
    public ApplicationDetail receive(UUID id) {
        UUID officerId = CurrentUser.id();
        Timestamp now = Timestamp.from(clock.instant());
        int updated = jdbc.update("""
                UPDATE HO_SO
                   SET TRANG_THAI = 'IN_REVIEW',
                       ID_CAN_BO = :officerId,
                       NGAY_SUA = :now,
                       NGUOI_SUA = :officerId
                 WHERE ID = :id AND TRANG_THAI = 'SUBMITTED'""",
                Map.of("officerId", officerId, "now", now, "id", id));
        if (updated == 0) {
            throwNotFoundOrConflict(id);
        }
        recordEvent(id, officerId, "RECEIVE", HoSoStatus.SUBMITTED, HoSoStatus.IN_REVIEW, null, now);
        log.info("application.received id={} by={}", id, officerId);
        return queries.get(id);
    }

    @Transactional(timeout = 5)
    public ApplicationDetail decide(UUID id, String decision, String note, Map<String, String> fields) {
        if (!fields.isEmpty()) {
            throw ApiException.invalidFields(fields);
        }
        HoSoStatus newStatus = DECISION_STATUS.get(decision);
        if (newStatus == null) {
            throw new IllegalArgumentException("Quyết định không hợp lệ: " + decision);
        }
        if (newStatus == HoSoStatus.APPROVED) {
            verifyBasicInfoBeforeApprove(id);
        }
        String trimmedNote = note == null || note.trim().isEmpty() ? null : note.trim();
        UUID officerId = CurrentUser.id();
        Timestamp now = Timestamp.from(clock.instant());

        Map<String, Object> params = new HashMap<>();
        params.put("newStatus", newStatus.name());
        params.put("note", trimmedNote);
        params.put("now", now);
        params.put("officerId", officerId);
        params.put("id", id);

        int updated = jdbc.update("""
                UPDATE HO_SO
                   SET TRANG_THAI = :newStatus,
                       GHI_CHU_CAN_BO = :note,
                       NGAY_SUA = :now,
                       NGUOI_SUA = :officerId
                 WHERE ID = :id
                   AND TRANG_THAI = 'IN_REVIEW'""", params);
        if (updated == 0) {
            throwNotFoundOrConflict(id);
        }
        recordEvent(id, officerId, decision, HoSoStatus.IN_REVIEW, newStatus, trimmedNote, now);
        log.info("application.decided id={} decision={} by={}", id, decision, officerId);
        return queries.get(id);
    }

    @Transactional(timeout = 10)
    public AutoRejectApplicationsResponse autoRejectMismatch() {
        List<Map<String, Object>> candidates = jdbc.queryForList("""
                SELECT a.ID, a.MA_HO_SO, a.TRANG_THAI, a.DU_LIEU_TO_KHAI::text AS DU_LIEU_TO_KHAI,
                       p.MA_THU_TUC, p.ANH_XA_DIEN_SAN::text AS ANH_XA_DIEN_SAN
                  FROM HO_SO a
                  JOIN THU_TUC p ON p.ID = a.ID_THU_TUC
                 WHERE a.TRANG_THAI IN ('SUBMITTED', 'IN_REVIEW')
                 ORDER BY a.NGAY_NOP ASC, a.ID ASC""", Map.of());

        UUID officerId = CurrentUser.id();
        Timestamp now = Timestamp.from(clock.instant());
        List<String> rejectedCodes = new ArrayList<>();

        for (Map<String, Object> row : candidates) {
            var check = basicInfoCheck.kiemTraHoSo(
                    (String) row.get("anh_xa_dien_san"),
                    (String) row.get("du_lieu_to_khai"),
                    (String) row.get("ma_thu_tuc"));
            if (check.matched()) {
                continue;
            }
            UUID appId = (UUID) row.get("id");
            HoSoStatus prevStatus = HoSoStatus.valueOf((String) row.get("trang_thai"));
            String reason = "Tự động từ chối do không khớp thông tin cơ bản: " + String.join(", ", check.mismatches());

            int updated = jdbc.update("""
                    UPDATE HO_SO
                       SET TRANG_THAI = 'REJECTED',
                           GHI_CHU_CAN_BO = :reason,
                           NGAY_SUA = :now,
                           NGUOI_SUA = :officerId
                     WHERE ID = :id
                       AND TRANG_THAI IN ('SUBMITTED', 'IN_REVIEW')""",
                    Map.of("reason", reason, "now", now, "officerId", officerId, "id", appId));
            if (updated > 0) {
                recordEvent(appId, officerId, "AUTO_REJECT", prevStatus, HoSoStatus.REJECTED, reason, now);
                String code = (String) row.get("ma_ho_so");
                rejectedCodes.add(code != null ? code : appId.toString());
            }
        }

        log.info("application.auto_reject checked={} rejected={} by={}",
                candidates.size(), rejectedCodes.size(), officerId);
        return new AutoRejectApplicationsResponse(candidates.size(), rejectedCodes.size(), List.copyOf(rejectedCodes));
    }

    private void verifyBasicInfoBeforeApprove(UUID id) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT a.TRANG_THAI, a.DU_LIEU_TO_KHAI::text AS DU_LIEU_TO_KHAI,
                       p.MA_THU_TUC, p.ANH_XA_DIEN_SAN::text AS ANH_XA_DIEN_SAN
                  FROM HO_SO a
                  JOIN THU_TUC p ON p.ID = a.ID_THU_TUC
                 WHERE a.ID = :id AND a.TRANG_THAI <> 'DRAFT'""", Map.of("id", id));
        if (rows.isEmpty()) {
            throw ApiException.of(HttpStatus.NOT_FOUND, "MSG-E010", "hồ sơ");
        }
        Map<String, Object> row = rows.get(0);
        if (!"IN_REVIEW".equals(row.get("trang_thai"))) {
            throw ApiException.of(HttpStatus.CONFLICT, "MSG-E011");
        }
        var check = basicInfoCheck.kiemTraHoSo(
                (String) row.get("anh_xa_dien_san"),
                (String) row.get("du_lieu_to_khai"),
                (String) row.get("ma_thu_tuc"));
        if (!check.matched()) {
            throw ApiException.of(HttpStatus.BAD_REQUEST, "MSG-E021", String.join(", ", check.mismatches()));
        }
    }

    private void throwNotFoundOrConflict(UUID id) {
        boolean exists = !jdbc.queryForList(
                "SELECT 1 FROM HO_SO WHERE ID = :id AND TRANG_THAI <> 'DRAFT'",
                Map.of("id", id)).isEmpty();
        if (exists) {
            throw ApiException.of(HttpStatus.CONFLICT, "MSG-E011");
        }
        throw ApiException.of(HttpStatus.NOT_FOUND, "MSG-E010", "hồ sơ");
    }

    private void recordEvent(UUID appId, UUID officerId, String action, HoSoStatus fromStatus,
                             HoSoStatus toStatus, String note, Timestamp now) {
        Map<String, Object> params = new HashMap<>();
        params.put("eventId", UUID.randomUUID());
        params.put("appId", appId);
        params.put("officerId", officerId);
        params.put("action", action);
        params.put("fromStatus", fromStatus.name());
        params.put("toStatus", toStatus.name());
        params.put("note", note);
        params.put("now", now);
        jdbc.update("""
                INSERT INTO LICH_SU_HO_SO (
                    ID, ID_HO_SO, ID_NGUOI_THUC_HIEN, THAO_TAC,
                    TRANG_THAI_TRUOC, TRANG_THAI_SAU, GHI_CHU,
                    NGAY_TAO, NGUOI_TAO, NGAY_SUA, NGUOI_SUA
                ) VALUES (
                    :eventId, :appId, :officerId, :action,
                    :fromStatus, :toStatus, :note,
                    :now, :officerId, :now, :officerId
                )""", params);
    }
}
