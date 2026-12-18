/*
 * Đối chiếu tờ khai với dữ liệu dân cư, hộ gia đình, quan hệ nhân thân, GPLX, GKSK mới nhất (F-OFF-013,
 * DD-API-OFF-003 v0.4). Chỉ đọc, không lưu kết quả. Không log số định danh hay giá trị trường.
 */
package vn.tthc.officer.service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import vn.tthc.officer.service.AnhXaDienSan.Cond;
import vn.tthc.officer.service.AnhXaDienSan.Field;
import vn.tthc.officer.web.ApiException;
import vn.tthc.officer.web.DoiChieuDtos.Item;
import vn.tthc.officer.web.DoiChieuDtos.Subject;
import vn.tthc.officer.web.DoiChieuDtos.Summary;
import vn.tthc.officer.web.DoiChieuDtos.VerificationResult;

@Service
public class DoiChieuService {

    private static final Logger log = LoggerFactory.getLogger(DoiChieuService.class);

    private final NamedParameterJdbcTemplate jdbc;
    private final ObjectMapper mapper;
    private final Clock clock;
    private final KiemTraThongTinCoBan basicInfoCheck;

    public DoiChieuService(NamedParameterJdbcTemplate jdbc, ObjectMapper mapper, Clock clock,
                           KiemTraThongTinCoBan basicInfoCheck) {
        this.jdbc = jdbc;
        this.mapper = mapper;
        this.clock = clock;
        this.basicInfoCheck = basicInfoCheck;
    }

    @Transactional(readOnly = true, timeout = 5)
    public VerificationResult verify(UUID id) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT a.ID, a.ID_NGUOI_NOP, a.DU_LIEU_TO_KHAI::text AS DU_LIEU_TO_KHAI,
                       p.MA_THU_TUC, p.ANH_XA_DIEN_SAN::text AS ANH_XA_DIEN_SAN
                  FROM HO_SO a JOIN THU_TUC p ON p.ID = a.ID_THU_TUC
                 WHERE a.ID = :id AND a.TRANG_THAI <> 'DRAFT'""", Map.of("id", id));
        if (rows.isEmpty()) {
            throw ApiException.of(HttpStatus.NOT_FOUND, "MSG-E010", "hồ sơ");
        }
        Map<String, Object> app = rows.get(0);
        String mappingJson = (String) app.get("anh_xa_dien_san");
        if (mappingJson == null) {
            return new VerificationResult(id, clock.instant(), false, new Summary(0, 0, 0, 0),
                    List.of(), List.of(), true, List.of());
        }
        String procedureCode = (String) app.get("ma_thu_tuc");
        AnhXaDienSan mapping = parse(mappingJson, procedureCode);
        JsonNode form = mapper.readTree((String) app.get("du_lieu_to_khai"));
        UUID applicantId = (UUID) app.get("id_nguoi_nop");

        Set<String> citizenIds = new LinkedHashSet<>();
        Set<String> soGplxList = new LinkedHashSet<>();
        Set<String> soGkskList = new LinkedHashSet<>();
        for (AnhXaDienSan.Subject s : mapping.subjects()) {
            String src = src(s.source());
            if (hasText(s.arrayKey())) {
                JsonNode arr = form.get(s.arrayKey());
                if (arr != null && arr.isArray()) {
                    for (JsonNode el : arr) {
                        collectId(src, GiaTriDanCu.normalize("CODE", el.get(s.idKey())), citizenIds, soGplxList, soGkskList);
                    }
                }
            } else {
                collectId(src, GiaTriDanCu.normalize("CODE", form.get(s.idKey())), citizenIds, soGplxList, soGkskList);
            }
            for (Field f : s.fields()) {
                if (hasText(f.headKey())) {
                    String h = GiaTriDanCu.normalize("CODE", form.get(f.headKey()));
                    if (h != null) citizenIds.add(h);
                }
            }
        }

        Context ctx = loadContext(mapping, applicantId, citizenIds, soGplxList, soGkskList);
        String declarantCccd = findDeclarantCccd(form, mapping, ctx);

        List<Subject> subjects = new ArrayList<>();
        List<Item> items = new ArrayList<>();
        for (AnhXaDienSan.Subject s : mapping.subjects()) {
            String src = src(s.source());
            if (hasText(s.arrayKey())) {
                JsonNode arr = form.get(s.arrayKey());
                int count = (arr != null && arr.isArray()) ? arr.size() : 0;
                boolean anyFound = false;
                if (count > 0) {
                    for (int i = 0; i < count; i++) {
                        JsonNode el = arr.get(i);
                        String entityId = GiaTriDanCu.normalize("CODE", el.get(s.idKey()));
                        Map<String, Object> rec = lookupPrimary(src, entityId, s.householdType(), ctx);
                        if (rec != null) anyFound = true;
                        for (Field f : s.fields()) {
                            String itemKey = s.arrayKey() + "[" + i + "]." + f.key();
                            String itemLabel = f.label() + " #" + (i + 1);
                            Item item = compare(s, f, itemKey, itemLabel, el, form, entityId, rec, declarantCccd, ctx);
                            if (item != null) items.add(item);
                        }
                    }
                }
                subjects.add(new Subject(s.name(), s.label(), count > 0 ? String.valueOf(count) : null, anyFound));
            } else {
                String entityId = GiaTriDanCu.normalize("CODE", form.get(s.idKey()));
                Map<String, Object> rec = lookupPrimary(src, entityId, s.householdType(), ctx);
                subjects.add(new Subject(s.name(), s.label(), entityId, rec != null));
                for (Field f : s.fields()) {
                    Item item = compare(s, f, f.key(), f.label(), form, form, entityId, rec, declarantCccd, ctx);
                    if (item != null) items.add(item);
                }
            }
        }

        Summary summary = Summary.of(items);
        var basicCheck = basicInfoCheck.kiemTraHoSo(mapping, form, ctx.congDans, procedureCode);
        log.info("application.verification id={} match={} mismatch={} empty={} notFound={}", id, summary.match(),
                summary.mismatch(), summary.empty(), summary.notFound());
        return new VerificationResult(id, clock.instant(), true, summary, subjects, items,
                basicCheck.matched(), basicCheck.mismatches());
    }

    private Context loadContext(AnhXaDienSan mapping, UUID applicantId,
                                Set<String> citizenIds, Set<String> soGplxList, Set<String> soGkskList) {
        Map<String, Object> applicant = null;
        String applicantCccd = null;
        if (applicantId != null) {
            List<Map<String, Object>> users = jdbc.queryForList("SELECT * FROM NGUOI_DUNG WHERE ID = :id",
                    Map.of("id", applicantId));
            if (!users.isEmpty()) {
                applicant = users.get(0);
                applicantCccd = str(applicant, "so_cccd");
            }
        }

        Map<String, Map<String, Object>> congDans = new HashMap<>();
        Map<String, List<Map<String, Object>>> memberHouseholds = new HashMap<>();
        Map<String, List<Map<String, Object>>> headHouseholds = new HashMap<>();
        Map<String, Set<String>> relations = new HashMap<>();

        if (!citizenIds.isEmpty()) {
            jdbc.queryForList("SELECT * FROM CONG_DAN WHERE SO_CCCD IN (:ids)", Map.of("ids", citizenIds))
                    .forEach(r -> congDans.put(str(r, "so_cccd"), r));

            boolean needHouseholds = usesHouseholdData(mapping);
            if (needHouseholds) {
                Set<UUID> seenHeadHousehold = new HashSet<>();
                List<Map<String, Object>> hhRows = jdbc.queryForList("""
                        SELECT tv.ID_HO_GIA_DINH, tv.SO_CCCD, tv.QUAN_HE_VOI_CHU_HO, tv.HIEU_LUC_DEN AS TV_HIEU_LUC_DEN,
                               h.MA_HO, h.LOAI_HO, h.SO_CCCD_CHU_HO, h.SO_CCCD_CHU_SO_HUU,
                               h.MA_TINH, h.TEN_TINH, h.MA_XA, h.TEN_XA, h.DIA_CHI_CHI_TIET, h.HIEU_LUC_DEN AS HO_HIEU_LUC_DEN,
                               ch.HO_TEN AS HO_TEN_CHU_HO
                          FROM HO_GIA_DINH h
                          JOIN THANH_VIEN_HO tv ON tv.ID_HO_GIA_DINH = h.ID AND tv.DANG_CU_TRU = TRUE
                          LEFT JOIN CONG_DAN ch ON ch.SO_CCCD = h.SO_CCCD_CHU_HO
                         WHERE h.TRANG_THAI = 'ACTIVE'
                           AND (tv.SO_CCCD IN (:ids) OR h.SO_CCCD_CHU_HO IN (:ids))""",
                        Map.of("ids", citizenIds));
                for (Map<String, Object> r : hhRows) {
                    String memberCccd = str(r, "so_cccd");
                    if (memberCccd != null) {
                        memberHouseholds.computeIfAbsent(memberCccd, k -> new ArrayList<>()).add(r);
                    }
                    String headCccd = str(r, "so_cccd_chu_ho");
                    UUID hhId = (UUID) r.get("id_ho_gia_dinh");
                    if (headCccd != null && hhId != null && seenHeadHousehold.add(hhId)) {
                        headHouseholds.computeIfAbsent(headCccd, k -> new ArrayList<>()).add(r);
                    }
                }
            }

            if (usesType(mapping, "CONSENT_ROLE")) {
                jdbc.queryForList("""
                        SELECT SO_CCCD, SO_CCCD_LIEN_QUAN, LOAI_QUAN_HE
                          FROM QUAN_HE_NHAN_THAN
                         WHERE DANG_HIEU_LUC = TRUE
                           AND SO_CCCD IN (:ids)""", Map.of("ids", citizenIds))
                        .forEach(r -> relations.computeIfAbsent(
                                str(r, "so_cccd") + ":" + str(r, "so_cccd_lien_quan"),
                                k -> new HashSet<>()).add(str(r, "loai_quan_he")));
            }
        }

        Map<String, Map<String, Object>> gplxs = new HashMap<>();
        if (!soGplxList.isEmpty()) {
            jdbc.queryForList("""
                    SELECT SO_GPLX, SO_CCCD, HANG_GPLX, DON_VI_CAP, NGAY_CAP, NGAY_HET_HAN,
                           NGAY_TRUNG_TUYEN, CHAT_LIEU, TRANG_THAI, BI_TUOC_DEN_NGAY, DIEM_GPLX
                      FROM GIAY_PHEP_LAI_XE
                     WHERE SO_GPLX IN (:ids)""", Map.of("ids", soGplxList))
                    .forEach(r -> gplxs.put(str(r, "so_gplx"), r));
        }

        Map<String, Map<String, Object>> gksks = new HashMap<>();
        if (!soGkskList.isEmpty()) {
            jdbc.queryForList("""
                    SELECT SO_GKSK, SO_CCCD, NOI_KHAM, NGAY_KET_LUAN, BAC_SI_KET_LUAN,
                           KET_LUAN, HANG_DU_DIEU_KIEN, DU_DIEU_KIEN, HIEU_LUC_DEN
                      FROM GIAY_KHAM_SUC_KHOE
                     WHERE SO_GKSK IN (:ids)""", Map.of("ids", soGkskList))
                    .forEach(r -> gksks.put(str(r, "so_gksk"), r));
        }

        return new Context(applicant, applicantCccd, congDans, memberHouseholds, headHouseholds, relations, gplxs, gksks);
    }

    private Item compare(AnhXaDienSan.Subject s, Field f, String itemKey, String itemLabel,
                         JsonNode itemNode, JsonNode rootForm, String entityId,
                         Map<String, Object> subjectRec, String declarantCccd, Context ctx) {
        if (!Cond.holds(f.when(), itemNode)) return null;
        JsonNode value = itemNode.get(f.key());
        String type = f.type();
        String submitted = HienThiDanCu.submitted(value, type);

        if ("RELATION".equals(type)) {
            String head = GiaTriDanCu.normalize("CODE", rootForm.get(f.headKey()));
            if (entityId == null || head == null) return null;
            Map<String, Object> membership = findMembershipByHead(entityId, head, ctx);
            if (membership == null) return null;
            if (GiaTriDanCu.isEmpty(value)) return item(s, itemKey, itemLabel, type, submitted, null, "EMPTY");
            String rel = str(membership, "quan_he_voi_chu_ho");
            return item(s, itemKey, itemLabel, type, submitted, rel,
                    GiaTriDanCu.same("CODE", value, rel) ? "MATCH" : "MISMATCH");
        }

        if (GiaTriDanCu.isEmpty(value)) {
            return item(s, itemKey, itemLabel, type, submitted, null, "EMPTY");
        }

        return switch (type) {
            case "HEAD" -> compareHead(s, itemKey, itemLabel, type, submitted, entityId, subjectRec, ctx);
            case "SAME_HOUSEHOLD" -> compareSameHousehold(s, itemKey, itemLabel, type, submitted, entityId, subjectRec, declarantCccd, ctx);
            case "WITHIN_HEAD_TERM" -> compareWithinHeadTerm(s, f, itemKey, itemLabel, type, submitted, value, rootForm, ctx);
            case "CONSENT_ROLE" -> compareConsentRole(s, f, itemKey, itemLabel, type, submitted, value, entityId, subjectRec, rootForm, declarantCccd, ctx);
            case "LICENSE_STATUS" -> compareLicenseStatus(s, itemKey, itemLabel, type, submitted, entityId, subjectRec, rootForm, ctx);
            case "HEALTH_CERT_VALID" -> compareHealthCert(s, itemKey, itemLabel, type, submitted, entityId, subjectRec, rootForm, ctx);
            default -> compareStandard(s, f, itemKey, itemLabel, type, submitted, value, entityId, subjectRec, ctx);
        };
    }

    private Item compareStandard(AnhXaDienSan.Subject s, Field f, String itemKey, String itemLabel, String type,
                                 String submitted, JsonNode value, String entityId,
                                 Map<String, Object> subjectRec, Context ctx) {
        String fieldSrc = hasText(f.source()) ? f.source().toUpperCase(Locale.ROOT) : src(s.source());
        if ("NGUOI_DUNG".equals(fieldSrc)) {
            if (ctx.applicant == null) {
                return item(s, itemKey, itemLabel, type, submitted, null, "NOT_FOUND");
            }
            Object raw = HienThiDanCu.column(ctx.applicant, f.column());
            return item(s, itemKey, itemLabel, type, submitted, HienThiDanCu.registry(ctx.applicant, f.column(), type),
                    GiaTriDanCu.same(type, value, raw) ? "MATCH" : "MISMATCH");
        }
        if ("HO_GIA_DINH".equals(fieldSrc)) {
            String hhType = hasText(f.householdType()) ? f.householdType() : s.householdType();
            Map<String, Object> hh = findHouseholdByType(entityId, hhType, ctx);
            if (hh != null) {
                Object raw = HienThiDanCu.column(hh, f.column());
                return item(s, itemKey, itemLabel, type, submitted, HienThiDanCu.registry(hh, f.column(), type),
                        GiaTriDanCu.same(type, value, raw) ? "MATCH" : "MISMATCH");
            }
            Map<String, Object> cd = ctx.congDans.get(entityId);
            if (cd == null) {
                return item(s, itemKey, itemLabel, type, submitted, null, "NOT_FOUND");
            }
            String fallbackCol = mapHouseholdFallbackColumn(hhType, f.column());
            Object raw = HienThiDanCu.column(cd, fallbackCol);
            return item(s, itemKey, itemLabel, type, submitted, HienThiDanCu.registry(cd, fallbackCol, type),
                    GiaTriDanCu.same(type, value, raw) ? "MATCH" : "MISMATCH");
        }
        if (subjectRec == null) {
            return item(s, itemKey, itemLabel, type, submitted, null, "NOT_FOUND");
        }
        Object raw = HienThiDanCu.column(subjectRec, f.column());
        return item(s, itemKey, itemLabel, type, submitted, HienThiDanCu.registry(subjectRec, f.column(), type),
                GiaTriDanCu.same(type, value, raw) ? "MATCH" : "MISMATCH");
    }

    private Item compareHead(AnhXaDienSan.Subject s, String itemKey, String itemLabel, String type, String submitted,
                             String entityId, Map<String, Object> subjectRec, Context ctx) {
        if (subjectRec == null) {
            return item(s, itemKey, itemLabel, type, submitted, null, "NOT_FOUND");
        }
        List<Map<String, Object>> heads = ctx.headHouseholds.get(entityId);
        if (heads != null && !heads.isEmpty()) {
            String maHo = str(heads.get(0), "ma_ho");
            return item(s, itemKey, itemLabel, type, submitted, "Đứng tên chủ hộ (Mã hộ: " + maHo + ")", "MATCH");
        }
        List<Map<String, Object>> memberships = ctx.memberHouseholds.get(entityId);
        if (memberships != null && !memberships.isEmpty()) {
            Map<String, Object> hh = memberships.stream()
                    .filter(r -> "THUONG_TRU".equals(str(r, "loai_ho")))
                    .findFirst().orElse(memberships.get(0));
            String headName = str(hh, "ho_ten_chu_ho");
            String msg = headName != null
                    ? "Không đứng tên chủ hộ (chủ hộ: " + headName + ")"
                    : "Không đứng tên chủ hộ";
            return item(s, itemKey, itemLabel, type, submitted, msg, "MISMATCH");
        }
        return item(s, itemKey, itemLabel, type, submitted, "Không đứng tên chủ hộ", "MISMATCH");
    }

    private Item compareSameHousehold(AnhXaDienSan.Subject s, String itemKey, String itemLabel, String type,
                                      String submitted, String memberCccd, Map<String, Object> subjectRec,
                                      String declarantCccd, Context ctx) {
        if (subjectRec == null || declarantCccd == null || ctx.congDans.get(declarantCccd) == null) {
            return item(s, itemKey, itemLabel, type, submitted, null, "NOT_FOUND");
        }
        List<Map<String, Object>> declarantHhs = ctx.memberHouseholds.getOrDefault(declarantCccd, List.of());
        List<Map<String, Object>> memberHhs = ctx.memberHouseholds.getOrDefault(memberCccd, List.of());
        for (Map<String, Object> dh : declarantHhs) {
            Object dhId = dh.get("id_ho_gia_dinh");
            for (Map<String, Object> mh : memberHhs) {
                if (dhId != null && dhId.equals(mh.get("id_ho_gia_dinh"))) {
                    return item(s, itemKey, itemLabel, type, submitted,
                            "Cùng hộ (Mã hộ: " + str(dh, "ma_ho") + ")", "MATCH");
                }
            }
        }
        return item(s, itemKey, itemLabel, type, submitted, "Không cùng hộ gia đình với người đề nghị", "MISMATCH");
    }

    private Item compareWithinHeadTerm(AnhXaDienSan.Subject s, Field f, String itemKey, String itemLabel, String type,
                                       String submitted, JsonNode value, JsonNode rootForm, Context ctx) {
        String head = GiaTriDanCu.normalize("CODE", rootForm.get(f.headKey()));
        if (head == null || ctx.congDans.get(head) == null) {
            return item(s, itemKey, itemLabel, type, submitted, null, "NOT_FOUND");
        }
        List<Map<String, Object>> heads = ctx.headHouseholds.get(head);
        if (heads == null || heads.isEmpty()) {
            return item(s, itemKey, itemLabel, type, submitted, "Chủ hộ không đứng tên hộ đang hoạt động", "MISMATCH");
        }
        Map<String, Object> tamTruHh = heads.stream()
                .filter(h -> "TAM_TRU".equals(str(h, "loai_ho")))
                .findFirst().orElse(heads.get(0));
        Object rawExpiry = tamTruHh.get("ho_hieu_luc_den");
        if (rawExpiry == null) {
            return item(s, itemKey, itemLabel, type, submitted, "Không giới hạn thời hạn", "MATCH");
        }
        LocalDate expiry = toLocalDate(rawExpiry);
        LocalDate requested = parseIsoDate(GiaTriDanCu.normalize("DATE", value));
        String expDisplay = HienThiDanCu.formatDate(expiry);
        if (requested != null && !requested.isAfter(expiry)) {
            return item(s, itemKey, itemLabel, type, submitted, "Trong hạn chủ hộ (" + expDisplay + ")", "MATCH");
        }
        return item(s, itemKey, itemLabel, type, submitted,
                "Vượt hạn hộ tạm trú chủ hộ (hết hạn: " + expDisplay + ")", "MISMATCH");
    }

    private Item compareConsentRole(AnhXaDienSan.Subject s, Field f, String itemKey, String itemLabel, String type,
                                    String submitted, JsonNode value, String entityId, Map<String, Object> subjectRec,
                                    JsonNode rootForm, String declarantCccd, Context ctx) {
        if (subjectRec == null) {
            return item(s, itemKey, itemLabel, type, submitted, null, "NOT_FOUND");
        }
        String role = GiaTriDanCu.normalize("CODE", value);
        String head = GiaTriDanCu.normalize("CODE", rootForm.get(f.headKey()));
        if ("CHU_HO".equals(role)) {
            if (head != null && head.equals(entityId) && ctx.headHouseholds.containsKey(entityId)) {
                return item(s, itemKey, itemLabel, type, submitted, "CHU_HO", "MATCH");
            }
            return item(s, itemKey, itemLabel, type, submitted, "Không phải chủ hộ tạm trú", "MISMATCH");
        }
        if ("CHU_SO_HUU".equals(role)) {
            List<Map<String, Object>> heads = head == null ? List.of() : ctx.headHouseholds.getOrDefault(head, List.of());
            boolean isOwner = heads.stream().anyMatch(h -> entityId.equals(str(h, "so_cccd_chu_so_huu")));
            return isOwner
                    ? item(s, itemKey, itemLabel, type, submitted, "CHU_SO_HUU", "MATCH")
                    : item(s, itemKey, itemLabel, type, submitted, "Không phải chủ sở hữu chỗ ở", "MISMATCH");
        }
        if ("CHA_ME_GIAM_HO".equals(role)) {
            if (declarantCccd == null) {
                return item(s, itemKey, itemLabel, type, submitted, null, "NOT_FOUND");
            }
            Set<String> rels = ctx.relations.getOrDefault(declarantCccd + ":" + entityId, Set.of());
            for (String valid : List.of("CHA", "ME", "NGUOI_GIAM_HO")) {
                if (rels.contains(valid)) {
                    return item(s, itemKey, itemLabel, type, submitted, valid, "MATCH");
                }
            }
            return item(s, itemKey, itemLabel, type, submitted, "Không có quan hệ cha/mẹ/người giám hộ", "MISMATCH");
        }
        return item(s, itemKey, itemLabel, type, submitted, "Vai trò không hợp lệ", "MISMATCH");
    }

    private Item compareLicenseStatus(AnhXaDienSan.Subject s, String itemKey, String itemLabel, String type,
                                      String submitted, String entityId, Map<String, Object> subjectRec,
                                      JsonNode rootForm, Context ctx) {
        if (subjectRec == null) {
            return item(s, itemKey, itemLabel, type, submitted, null, "NOT_FOUND");
        }
        String ownerCccd = ctx.applicantCccd != null ? ctx.applicantCccd
                : GiaTriDanCu.normalize("CODE", rootForm.get("soCccd"));
        if (ownerCccd != null && !ownerCccd.equals(str(subjectRec, "so_cccd"))) {
            return item(s, itemKey, itemLabel, type, submitted, "GPLX không thuộc người nộp hồ sơ", "MISMATCH");
        }
        String status = str(subjectRec, "trang_thai");
        String until = HienThiDanCu.formatDate(subjectRec.get("bi_tuoc_den_ngay"));
        String detail = status + (until != null ? " (bị tước đến: " + until + ")" : "");
        if ("SUSPENDED".equals(status) || "REVOKED".equals(status)) {
            return item(s, itemKey, itemLabel, type, submitted, detail, "MISMATCH");
        }
        return item(s, itemKey, itemLabel, type, submitted, status, "MATCH");
    }

    private Item compareHealthCert(AnhXaDienSan.Subject s, String itemKey, String itemLabel, String type,
                                   String submitted, String entityId, Map<String, Object> subjectRec,
                                   JsonNode rootForm, Context ctx) {
        if (subjectRec == null) {
            return item(s, itemKey, itemLabel, type, submitted, null, "NOT_FOUND");
        }
        String ownerCccd = ctx.applicantCccd != null ? ctx.applicantCccd
                : GiaTriDanCu.normalize("CODE", rootForm.get("soCccd"));
        if (ownerCccd != null && !ownerCccd.equals(str(subjectRec, "so_cccd"))) {
            return item(s, itemKey, itemLabel, type, submitted, "GKSK không thuộc người nộp hồ sơ", "MISMATCH");
        }
        boolean qualified = Boolean.TRUE.equals(subjectRec.get("du_dieu_kien"));
        LocalDate expiry = toLocalDate(subjectRec.get("hieu_luc_den"));
        LocalDate today = LocalDate.now(clock.withZone(GiaTriDanCu.ZONE));
        String expStr = HienThiDanCu.formatDate(expiry);
        if (!qualified) {
            return item(s, itemKey, itemLabel, type, submitted, "Không đủ điều kiện sức khỏe", "MISMATCH");
        }
        if (expiry == null || expiry.isBefore(today)) {
            return item(s, itemKey, itemLabel, type, submitted, "Đã hết hạn (" + expStr + ")", "MISMATCH");
        }
        return item(s, itemKey, itemLabel, type, submitted, "Đủ điều kiện (hạn đến: " + expStr + ")", "MATCH");
    }

    private static Map<String, Object> lookupPrimary(String src, String entityId, String householdType, Context ctx) {
        if (entityId == null) return null;
        return switch (src) {
            case "GIAY_PHEP_LAI_XE" -> ctx.gplxs.get(entityId);
            case "GIAY_KHAM_SUC_KHOE" -> ctx.gksks.get(entityId);
            case "NGUOI_DUNG" -> ctx.applicant;
            case "HO_GIA_DINH" -> {
                Map<String, Object> hh = findHouseholdByType(entityId, householdType, ctx);
                yield hh != null ? hh : ctx.congDans.get(entityId);
            }
            default -> ctx.congDans.get(entityId);
        };
    }

    private static Map<String, Object> findHouseholdByType(String cccd, String householdType, Context ctx) {
        String want = hasText(householdType) ? householdType.toUpperCase(Locale.ROOT) : "THUONG_TRU";
        for (Map<String, Object> row : ctx.memberHouseholds.getOrDefault(cccd, List.of())) {
            if (want.equals(str(row, "loai_ho"))) return row;
        }
        return null;
    }

    private static Map<String, Object> findMembershipByHead(String memberCccd, String headCccd, Context ctx) {
        for (Map<String, Object> row : ctx.memberHouseholds.getOrDefault(memberCccd, List.of())) {
            if (headCccd.equals(str(row, "so_cccd_chu_ho"))) return row;
        }
        return null;
    }

    private static String findDeclarantCccd(JsonNode form, AnhXaDienSan mapping, Context ctx) {
        if (mapping.subjects() != null) {
            for (AnhXaDienSan.Subject s : mapping.subjects()) {
                if (s.self() && "CONG_DAN".equals(src(s.source()))) {
                    String cid = GiaTriDanCu.normalize("CODE", form.get(s.idKey()));
                    if (cid != null) return cid;
                }
            }
        }
        return ctx.applicantCccd;
    }

    private static String mapHouseholdFallbackColumn(String householdType, String col) {
        boolean tamTru = "TAM_TRU".equalsIgnoreCase(householdType);
        return switch (col.toUpperCase(Locale.ROOT)) {
            case "MA_TINH" -> tamTru ? "MA_TINH_HIEN_TAI" : "MA_TINH_THUONG_TRU";
            case "TEN_TINH" -> tamTru ? "TEN_TINH_HIEN_TAI" : "TEN_TINH_THUONG_TRU";
            case "MA_XA" -> tamTru ? "MA_XA_HIEN_TAI" : "MA_XA_THUONG_TRU";
            case "TEN_XA" -> tamTru ? "TEN_XA_HIEN_TAI" : "TEN_XA_THUONG_TRU";
            case "DIA_CHI_CHI_TIET" -> tamTru ? "DIA_CHI_HIEN_TAI" : "DIA_CHI_THUONG_TRU";
            case "DIA_CHI_HO_DAY_DU" -> tamTru ? "DIA_CHI_HIEN_TAI_DAY_DU" : "DIA_CHI_THUONG_TRU_DAY_DU";
            default -> col;
        };
    }

    private static void collectId(String src, String val, Set<String> citizenIds, Set<String> gplx, Set<String> gksk) {
        if (val == null) return;
        switch (src) {
            case "GIAY_PHEP_LAI_XE" -> gplx.add(val);
            case "GIAY_KHAM_SUC_KHOE" -> gksk.add(val);
            default -> citizenIds.add(val);
        }
    }

    private static boolean usesHouseholdData(AnhXaDienSan mapping) {
        if (mapping.subjects() == null) return false;
        for (AnhXaDienSan.Subject s : mapping.subjects()) {
            if ("HO_GIA_DINH".equalsIgnoreCase(s.source())) return true;
            for (Field f : s.fields()) {
                if ("HO_GIA_DINH".equalsIgnoreCase(f.source())) return true;
                String t = f.type();
                if ("HEAD".equals(t) || "RELATION".equals(t) || "SAME_HOUSEHOLD".equals(t)
                        || "WITHIN_HEAD_TERM".equals(t) || "CONSENT_ROLE".equals(t)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean usesType(AnhXaDienSan mapping, String type) {
        if (mapping.subjects() == null) return false;
        for (AnhXaDienSan.Subject s : mapping.subjects()) {
            for (Field f : s.fields()) {
                if (type.equals(f.type())) return true;
            }
        }
        return false;
    }

    private static String src(String s) {
        return hasText(s) ? s.toUpperCase(Locale.ROOT) : "CONG_DAN";
    }

    private static boolean hasText(String s) {
        return s != null && !s.isBlank();
    }

    private static String str(Map<String, Object> r, String k) {
        Object v = r == null ? null : r.get(k);
        return v == null ? null : v.toString();
    }

    private static LocalDate toLocalDate(Object v) {
        if (v == null) return null;
        if (v instanceof java.sql.Date sd) return sd.toLocalDate();
        if (v instanceof LocalDate ld) return ld;
        return LocalDate.parse(v.toString());
    }

    private static LocalDate parseIsoDate(String s) {
        if (s == null || !s.matches("\\d{4}-\\d{2}-\\d{2}")) return null;
        return LocalDate.parse(s);
    }

    private static Item item(AnhXaDienSan.Subject s, String key, String label, String type,
                             String submitted, String registry, String result) {
        return new Item(s.name(), key, label, type, submitted, registry, result);
    }

    private AnhXaDienSan parse(String json, String procedureCode) {
        try {
            AnhXaDienSan m = mapper.readValue(json, AnhXaDienSan.class);
            if (m.subjects() == null) throw new IllegalStateException("subjects null");
            return m;
        } catch (JacksonException | IllegalStateException e) {
            log.error("verification.mapping.invalid procedure={}", procedureCode, e);
            throw new IllegalStateException("ANH_XA_DIEN_SAN sai cấu trúc: " + procedureCode, e);
        }
    }

    private record Context(
            Map<String, Object> applicant,
            String applicantCccd,
            Map<String, Map<String, Object>> congDans,
            Map<String, List<Map<String, Object>>> memberHouseholds,
            Map<String, List<Map<String, Object>>> headHouseholds,
            Map<String, Set<String>> relations,
            Map<String, Map<String, Object>> gplxs,
            Map<String, Map<String, Object>> gksks) {}
}
