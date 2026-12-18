/*
 * Hồ sơ phía cán bộ: danh sách (DD-API-OFF-001), chi tiết (DD-API-OFF-002), tải tệp (DD-API-OFF-004). Mọi câu đọc
 * hồ sơ có TRANG_THAI <> 'DRAFT': cán bộ không bao giờ thấy nháp của người dân.
 */
package vn.tthc.officer.service;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;
import vn.tthc.officer.domain.HoSoStatus;
import vn.tthc.officer.security.CurrentUser;
import vn.tthc.officer.web.ApiException;
import vn.tthc.officer.web.HoSoDtos.ApplicationDetail;
import vn.tthc.officer.web.HoSoDtos.ApplicationRow;
import vn.tthc.officer.web.HoSoDtos.DocumentInfo;
import vn.tthc.officer.web.HoSoDtos.Download;
import vn.tthc.officer.web.HoSoDtos.EventInfo;
import vn.tthc.officer.web.Params.PageResult;

@Service
public class TraCuuHoSoService {

    private static final Logger log = LoggerFactory.getLogger(TraCuuHoSoService.class);

    private final NamedParameterJdbcTemplate jdbc;
    private final ObjectMapper mapper;
    private final LuuTruService storage;

    public TraCuuHoSoService(NamedParameterJdbcTemplate jdbc, ObjectMapper mapper, LuuTruService storage) {
        this.jdbc = jdbc;
        this.mapper = mapper;
        this.storage = storage;
    }

    @Transactional(readOnly = true, timeout = 5)
    public PageResult<ApplicationRow> list(HoSoStatus status, int page, int size) {
        Map<String, Object> p = status == null
                ? Map.of("size", size, "offset", (long) page * size)
                : Map.of("status", status.name(), "size", size, "offset", (long) page * size);
        String filter = status == null ? "a.TRANG_THAI <> 'DRAFT'" : "a.TRANG_THAI = :status";
        List<ApplicationRow> items = jdbc.query("""
                SELECT a.ID, a.MA_HO_SO, a.TRANG_THAI, a.NGAY_NOP, a.HAN_GIAI_QUYET,
                       p.MA_THU_TUC AS MA_THU_TUC, p.TEN_THU_TUC AS TEN_THU_TUC,
                       u.HO_TEN AS HO_TEN_NGUOI_NOP, u.SO_CCCD AS CCCD_NGUOI_NOP,
                       cb.HO_TEN AS TEN_CAN_BO_PHU_TRACH
                  FROM HO_SO a
                  JOIN THU_TUC p ON p.ID = a.ID_THU_TUC
                  JOIN NGUOI_DUNG u ON u.ID = a.ID_NGUOI_NOP
                  LEFT JOIN NGUOI_DUNG cb ON cb.ID = a.ID_CAN_BO
                 WHERE\s""" + filter + """
                \sORDER BY a.HAN_GIAI_QUYET ASC NULLS LAST, a.NGAY_NOP ASC, a.ID
                 LIMIT :size OFFSET :offset""", p, (rs, i) -> new ApplicationRow(
                Rows.uuid(rs, "id"), rs.getString("ma_ho_so"), rs.getString("ma_thu_tuc"), rs.getString("ten_thu_tuc"),
                rs.getString("ho_ten_nguoi_nop"), rs.getString("cccd_nguoi_nop"), Rows.instant(rs, "ngay_nop"),
                Rows.date(rs, "han_giai_quyet"), rs.getString("trang_thai"), rs.getString("ten_can_bo_phu_trach")));
        String countFilter = status == null ? "TRANG_THAI <> 'DRAFT'" : "TRANG_THAI = :status";
        Long total = jdbc.queryForObject("SELECT count(*) FROM HO_SO WHERE " + countFilter, p, Long.class);
        return PageResult.of(items, page, size, total == null ? 0 : total);
    }

    @Transactional(readOnly = true, timeout = 5)
    public ApplicationDetail get(UUID id) {
        Map<String, Object> p = Map.of("id", id);
        List<ApplicationDetail> found = jdbc.query("""
                SELECT a.*, p.MA_THU_TUC AS MA_THU_TUC, p.TEN_THU_TUC AS TEN_THU_TUC, p.SO_NGAY_XU_LY,
                       p.BIEU_MAU_JSON::text AS SCHEMA_JSON, p.GIAY_TO_YEU_CAU::text AS DOCS_JSON,
                       a.DU_LIEU_TO_KHAI::text AS DATA_JSON,
                       u.HO_TEN AS HO_TEN_NGUOI_NOP, u.SO_CCCD AS CCCD_NGUOI_NOP,
                       cb.HO_TEN AS TEN_CAN_BO_PHU_TRACH
                  FROM HO_SO a
                  JOIN THU_TUC p ON p.ID = a.ID_THU_TUC
                  JOIN NGUOI_DUNG u ON u.ID = a.ID_NGUOI_NOP
                  LEFT JOIN NGUOI_DUNG cb ON cb.ID = a.ID_CAN_BO
                 WHERE a.ID = :id AND a.TRANG_THAI <> 'DRAFT'""", p, (rs, i) -> new ApplicationDetail(
                Rows.uuid(rs, "id"), rs.getString("ma_ho_so"), rs.getString("trang_thai"), rs.getString("ma_thu_tuc"),
                rs.getString("ten_thu_tuc"), rs.getInt("so_ngay_xu_ly"), rs.getInt("phien_ban_bieu_mau"),
                mapper.readTree(rs.getString("schema_json")), mapper.readTree(rs.getString("docs_json")),
                mapper.readTree(rs.getString("data_json")), Rows.instant(rs, "ngay_nop"), Rows.date(rs, "han_giai_quyet"),
                Rows.instant(rs, "ngay_tao"), Rows.instant(rs, "ngay_sua"), rs.getString("ho_ten_nguoi_nop"),
                rs.getString("cccd_nguoi_nop"), Rows.uuid(rs, "id_can_bo"), rs.getString("ten_can_bo_phu_trach"),
                rs.getString("ghi_chu_can_bo"), List.of(), List.of()));
        if (found.isEmpty()) {
            throw ApiException.of(HttpStatus.NOT_FOUND, "MSG-E010", "hồ sơ");
        }
        List<DocumentInfo> documents = jdbc.query("""
                SELECT ID, MA_GIAY_TO, TEN_TEP, LOAI_TEP, DUNG_LUONG, NGAY_TAI
                  FROM TEP_HO_SO WHERE ID_HO_SO = :id
                 ORDER BY NGAY_TAI, ID""", p, (rs, i) -> new DocumentInfo(Rows.uuid(rs, "id"),
                rs.getString("ma_giay_to"), rs.getString("ten_tep"), rs.getString("loai_tep"),
                rs.getLong("dung_luong"), Rows.instant(rs, "ngay_tai")));
        List<EventInfo> events = jdbc.query("""
                SELECT e.THAO_TAC, e.TRANG_THAI_TRUOC, e.TRANG_THAI_SAU, e.GHI_CHU, e.NGAY_TAO, u.HO_TEN AS TEN_NGUOI_THUC_HIEN
                  FROM LICH_SU_HO_SO e JOIN NGUOI_DUNG u ON u.ID = e.ID_NGUOI_THUC_HIEN
                 WHERE e.ID_HO_SO = :id
                 ORDER BY e.NGAY_TAO, e.ID""", p, (rs, i) -> new EventInfo(rs.getString("thao_tac"),
                rs.getString("trang_thai_truoc"), rs.getString("trang_thai_sau"), rs.getString("ten_nguoi_thuc_hien"),
                rs.getString("ghi_chu"), Rows.instant(rs, "ngay_tao")));
        ApplicationDetail d = found.get(0);
        return new ApplicationDetail(d.id(), d.code(), d.status(), d.procedureCode(), d.procedureName(),
                d.processingDays(), d.formVersion(), d.formSchema(), d.requiredDocuments(), d.formData(),
                d.submittedAt(), d.dueDate(), d.createdAt(), d.updatedAt(), d.applicantName(), d.applicantCitizenId(),
                d.assigneeId(), d.assigneeName(), d.officerNote(), documents, events);
    }

    public Download download(UUID id, UUID docId) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT d.TEN_TEP, d.LOAI_TEP, d.KHOA_LUU_TRU
                  FROM TEP_HO_SO d
                  JOIN HO_SO a ON a.ID = d.ID_HO_SO
                 WHERE d.ID = :docId AND d.ID_HO_SO = :id AND a.TRANG_THAI <> 'DRAFT'""",
                Map.of("docId", docId, "id", id));
        if (rows.isEmpty()) {
            throw ApiException.of(HttpStatus.NOT_FOUND, "MSG-E010", "tệp đính kèm");
        }
        Map<String, Object> r = rows.get(0);
        byte[] content = storage.get((String) r.get("khoa_luu_tru"));
        log.info("document.downloaded applicationId={} documentId={} by={}", id, docId, CurrentUser.id());
        return new Download((String) r.get("ten_tep"), (String) r.get("loai_tep"), content);
    }
}
