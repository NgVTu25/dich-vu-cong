/*
 * Điền sẵn và khóa trường tờ khai từ dữ liệu dân cư, hộ gia đình, GPLX, GKSK và tài khoản (F-CIT-009,
 * DD-API-CIT-010 v0.4). Backend luôn ghi đè trường bị khóa khi tạo/lưu/nộp vì request có thể không đi qua giao
 * diện. Không log formData hay giá trị dân cư.
 */
package vn.tthc.citizen.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.MessageSource;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;
import vn.tthc.citizen.domain.CongDan;
import vn.tthc.citizen.domain.NguoiDung;
import vn.tthc.citizen.domain.ThuTuc;
import vn.tthc.citizen.repo.CongDanRepository;
import vn.tthc.citizen.repo.NguoiDungRepository;
import vn.tthc.citizen.repo.ThuTucRepository;
import vn.tthc.citizen.security.CurrentUser;
import vn.tthc.citizen.service.AnhXaDienSan.Cond;
import vn.tthc.citizen.service.AnhXaDienSan.Field;
import vn.tthc.citizen.service.AnhXaDienSan.Subject;
import vn.tthc.citizen.web.ApiException;
import vn.tthc.citizen.web.ApiExceptionHandler;

@Service
public class DienSanService {

    private static final Logger log = LoggerFactory.getLogger(DienSanService.class);

    private static final String SQL_HO_GIA_DINH = """
            SELECT h.ID, h.MA_HO, h.LOAI_HO, h.MA_TINH, h.TEN_TINH, h.MA_XA, h.TEN_XA,
                   h.DIA_CHI_CHI_TIET, h.HIEU_LUC_DEN
              FROM THANH_VIEN_HO tv
              JOIN HO_GIA_DINH h ON h.ID = tv.ID_HO_GIA_DINH
             WHERE tv.SO_CCCD = :soCccd
               AND tv.DANG_CU_TRU = TRUE
               AND h.TRANG_THAI = 'ACTIVE'
             ORDER BY tv.NGAY_VAO_HO DESC
            """;

    private static final String SQL_GPLX = """
            SELECT SO_GPLX, SO_CCCD, HANG_GPLX, DON_VI_CAP, NGAY_CAP, NGAY_HET_HAN,
                   NGAY_TRUNG_TUYEN, CHAT_LIEU, TRANG_THAI
              FROM GIAY_PHEP_LAI_XE
             WHERE SO_CCCD = :soCccd
             ORDER BY CASE WHEN TRANG_THAI IN ('ACTIVE', 'EXPIRED') THEN 0 ELSE 1 END, NGAY_CAP DESC
            """;

    private static final String SQL_GKSK_VALID = """
            SELECT SO_GKSK, SO_CCCD, NOI_KHAM, NGAY_KET_LUAN, BAC_SI_KET_LUAN, KET_LUAN,
                   HANG_DU_DIEU_KIEN, DU_DIEU_KIEN, HIEU_LUC_DEN
              FROM GIAY_KHAM_SUC_KHOE
             WHERE SO_CCCD = :soCccd
               AND DU_DIEU_KIEN = TRUE
               AND HIEU_LUC_DEN >= :todayVn
             ORDER BY NGAY_KET_LUAN DESC
             LIMIT 1
            """;

    private static final String SQL_GKSK_BY_NO = """
            SELECT SO_GKSK, SO_CCCD, NOI_KHAM, NGAY_KET_LUAN, BAC_SI_KET_LUAN, KET_LUAN,
                   HANG_DU_DIEU_KIEN, DU_DIEU_KIEN, HIEU_LUC_DEN
              FROM GIAY_KHAM_SUC_KHOE
             WHERE SO_GKSK = :soGksk
               AND SO_CCCD = :soCccd
             LIMIT 1
            """;

    private final ThuTucRepository procedures;
    private final NguoiDungRepository users;
    private final CongDanRepository registry;
    private final NamedParameterJdbcTemplate jdbc;
    private final ObjectMapper mapper;
    private final MessageSource messages;

    public DienSanService(ThuTucRepository procedures, NguoiDungRepository users,
                          CongDanRepository registry, NamedParameterJdbcTemplate jdbc,
                          ObjectMapper mapper, MessageSource messages) {
        this.procedures = procedures;
        this.users = users;
        this.registry = registry;
        this.jdbc = jdbc;
        this.mapper = mapper;
        this.messages = messages;
    }

    public record PrefillField(String key, JsonNode value, boolean lock, Cond prefillWhen, Cond when) {}

    public record PrefillResponse(boolean found, List<PrefillField> fields) {
        static PrefillResponse none() {
            return new PrefillResponse(false, List.of());
        }
    }

    @Transactional(readOnly = true, timeout = 5)
    public PrefillResponse prefill(String procedureCode) {
        String code = procedureCode == null ? "" : procedureCode.trim();
        if (code.isEmpty()) {
            throw ApiException.invalidFields(
                    Map.of("procedureCode", messages.getMessage("MSG-E008", new Object[] {"thủ tục"}, ApiExceptionHandler.VI)));
        }
        ThuTuc procedure = procedures.findByCode(code).filter(ThuTuc::isActive)
                .orElseThrow(() -> ApiException.of(HttpStatus.NOT_FOUND, "MSG-E010", "thủ tục"));
        List<Subject> subjects = mapping(procedure).selfSubjects();
        if (subjects.isEmpty()) {
            return PrefillResponse.none();
        }
        Sources sources = loadSources(subjects, CurrentUser.id(), null);
        if (sources.isEmpty()) {
            log.debug("prefill found=false fields=0");
            return PrefillResponse.none();
        }
        List<PrefillField> fields = new ArrayList<>();
        for (Subject s : subjects) {
            for (Field f : s.fields()) {
                if (f.comparesOnly()) continue;
                JsonNode value = GiaTriDanCu.prefillValue(f.type(), sources.resolve(s, f));
                if (value != null) {
                    fields.add(new PrefillField(f.key(), value, f.isLocked(), s.prefillWhen(), f.when()));
                }
            }
        }
        boolean found = !fields.isEmpty();
        log.debug("prefill found={} fields={}", found, fields.size());
        return new PrefillResponse(found, fields);
    }

    public void applyLocks(ThuTuc procedure, ObjectNode formData, UUID userId) {
        List<Subject> subjects = mapping(procedure).selfSubjects();
        if (subjects.isEmpty()) return;
        NguoiDung user = users.findById(userId).orElse(null);
        if (user == null || user.getCitizenId() == null || user.getCitizenId().isBlank()) return;

        Sources sources = loadSources(subjects, userId, formData);
        for (Subject s : subjects) {
            if (!Cond.holds(s.prefillWhen(), formData)) continue;
            for (Field f : s.fields()) {
                if (f.comparesOnly() || !Cond.holds(f.when(), formData)) continue;
                JsonNode value = GiaTriDanCu.prefillValue(f.type(), sources.resolve(s, f));
                if (value == null) continue;
                if (f.isLocked() || GiaTriDanCu.isEmpty(formData.get(f.key()))) {
                    formData.set(f.key(), value);
                }
            }
        }
    }

    private Sources loadSources(List<Subject> subjects, UUID userId, ObjectNode formData) {
        NguoiDung user = users.findById(userId).orElse(null);
        if (user == null) {
            return Sources.empty();
        }
        String soCccd = user.getCitizenId();
        CongDan congDan = (soCccd != null && !soCccd.isBlank()) ? registry.findById(soCccd).orElse(null) : null;

        boolean needHousehold = usesSource(subjects, "HO_GIA_DINH");
        boolean needGplx = usesSource(subjects, "GIAY_PHEP_LAI_XE");
        boolean needGksk = usesSource(subjects, "GIAY_KHAM_SUC_KHOE");

        Map<String, Map<String, Object>> households = new LinkedHashMap<>();
        if (needHousehold && soCccd != null && !soCccd.isBlank()) {
            for (Map<String, Object> row : jdbc.queryForList(SQL_HO_GIA_DINH, Map.of("soCccd", soCccd))) {
                String loaiHo = str(row, "loai_ho");
                if (loaiHo != null) {
                    households.putIfAbsent(loaiHo.toUpperCase(Locale.ROOT), row);
                }
            }
        }

        Map<String, Object> gplx = null;
        if (needGplx && soCccd != null && !soCccd.isBlank()) {
            List<Map<String, Object>> list = jdbc.queryForList(SQL_GPLX, Map.of("soCccd", soCccd));
            String selected = textField(formData, "soGplx");
            if (selected != null) {
                gplx = list.stream().filter(r -> selected.equals(str(r, "so_gplx"))).findFirst().orElse(null);
            }
            if (gplx == null && list.size() == 1) {
                gplx = list.get(0);
            }
        }

        Map<String, Object> gksk = null;
        if (needGksk && soCccd != null && !soCccd.isBlank()) {
            String selected = textField(formData, "soGkskDienTu");
            if (selected != null) {
                List<Map<String, Object>> byNo = jdbc.queryForList(SQL_GKSK_BY_NO,
                        Map.of("soGksk", selected, "soCccd", soCccd));
                if (!byNo.isEmpty()) gksk = byNo.get(0);
            }
            if (gksk == null) {
                List<Map<String, Object>> valid = jdbc.queryForList(SQL_GKSK_VALID,
                        Map.of("soCccd", soCccd, "todayVn", LocalDate.now(GiaTriDanCu.ZONE)));
                if (!valid.isEmpty()) gksk = valid.get(0);
            }
        }
        return new Sources(user, congDan, households, gplx, gksk);
    }

    private static boolean usesSource(List<Subject> subjects, String source) {
        for (Subject s : subjects) {
            if (source.equalsIgnoreCase(s.source())) return true;
            for (Field f : s.fields()) {
                if (source.equalsIgnoreCase(f.source())) return true;
            }
        }
        return false;
    }

    private static String textField(ObjectNode formData, String key) {
        if (formData == null) return null;
        JsonNode v = formData.get(key);
        if (v == null || !v.isValueNode()) return null;
        String s = v.asString().trim();
        return s.isEmpty() ? null : s;
    }

    private static String str(Map<String, Object> row, String key) {
        Object v = row == null ? null : row.get(key);
        return v == null ? null : v.toString();
    }

    private record Sources(NguoiDung user, CongDan congDan, Map<String, Map<String, Object>> households,
                           Map<String, Object> gplx, Map<String, Object> gksk) {
        static Sources empty() {
            return new Sources(null, null, Map.of(), null, null);
        }

        boolean isEmpty() {
            return user == null && congDan == null && households.isEmpty() && gplx == null && gksk == null;
        }

        Object resolve(Subject s, Field f) {
            String src = f.source() != null && !f.source().isBlank() ? f.source()
                    : (s.source() != null && !s.source().isBlank() ? s.source() : "CONG_DAN");
            String col = f.column();
            if (col == null || col.isBlank()) return null;
            return switch (src.toUpperCase(Locale.ROOT)) {
                case "CONG_DAN" -> congDan == null ? null : congDan.column(col);
                case "NGUOI_DUNG" -> user == null ? null : user.column(col);
                case "HO_GIA_DINH" -> resolveHousehold(
                        f.householdType() != null && !f.householdType().isBlank() ? f.householdType() : s.householdType(),
                        col);
                case "GIAY_PHEP_LAI_XE" -> gplx == null ? null : gplx.get(col.toLowerCase(Locale.ROOT));
                case "GIAY_KHAM_SUC_KHOE" -> gksk == null ? null : gksk.get(col.toLowerCase(Locale.ROOT));
                default -> throw new IllegalStateException("Nguồn không hỗ trợ trong ANH_XA_DIEN_SAN: " + src);
            };
        }

        private Object resolveHousehold(String householdType, String col) {
            String type = householdType == null || householdType.isBlank() ? "THUONG_TRU"
                    : householdType.toUpperCase(Locale.ROOT);
            String upperCol = col.toUpperCase(Locale.ROOT);
            Map<String, Object> row = households.get(type);
            if (row != null) {
                if ("DIA_CHI_HO_DAY_DU".equals(upperCol)) {
                    return CongDan.join(str(row, "dia_chi_chi_tiet"), str(row, "ten_xa"), str(row, "ten_tinh"));
                }
                return row.get(upperCol.toLowerCase(Locale.ROOT));
            }
            if (congDan == null) return null;
            boolean tamTru = "TAM_TRU".equals(type);
            String fallbackCol = switch (upperCol) {
                case "MA_TINH" -> tamTru ? "MA_TINH_HIEN_TAI" : "MA_TINH_THUONG_TRU";
                case "TEN_TINH" -> tamTru ? "TEN_TINH_HIEN_TAI" : "TEN_TINH_THUONG_TRU";
                case "MA_XA" -> tamTru ? "MA_XA_HIEN_TAI" : "MA_XA_THUONG_TRU";
                case "TEN_XA" -> tamTru ? "TEN_XA_HIEN_TAI" : "TEN_XA_THUONG_TRU";
                case "DIA_CHI_CHI_TIET" -> tamTru ? "DIA_CHI_HIEN_TAI" : "DIA_CHI_THUONG_TRU";
                case "DIA_CHI_HO_DAY_DU" -> tamTru ? "DIA_CHI_HIEN_TAI_DAY_DU" : "DIA_CHI_THUONG_TRU_DAY_DU";
                default -> throw new IllegalStateException("Cột không có trong HO_GIA_DINH: " + col);
            };
            return congDan.column(fallbackCol);
        }
    }

    AnhXaDienSan mapping(ThuTuc procedure) {
        String json = procedure.getPrefillMapping();
        if (json == null || json.isBlank()) {
            return new AnhXaDienSan(List.of());
        }
        try {
            AnhXaDienSan m = mapper.readValue(json, AnhXaDienSan.class);
            if (m.subjects() == null) throw new IllegalStateException("subjects null");
            return m;
        } catch (JacksonException | IllegalStateException e) {
            log.error("prefill.mapping.invalid procedure={}", procedure.getCode(), e);
            throw new IllegalStateException("ANH_XA_DIEN_SAN sai cấu trúc: " + procedure.getCode(), e);
        }
    }
}
