/*
 * Kiểm tra khớp thông tin cơ bản (Số CCCD, Họ và tên, Số điện thoại) với bảng CONG_DAN cho cả luồng duyệt hồ sơ
 * (API-OFF-003/009/010) và duyệt tài khoản người dân (API-OFF-006/007/011).
 */
package vn.tthc.officer.service;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import vn.tthc.officer.service.AnhXaDienSan.Cond;
import vn.tthc.officer.service.AnhXaDienSan.Field;
import vn.tthc.officer.service.AnhXaDienSan.Subject;

@Component
public class KiemTraThongTinCoBan {

    public record KetQuaKiemTraCoBan(boolean matched, List<String> mismatches) {}

    private final NamedParameterJdbcTemplate jdbc;
    private final ObjectMapper mapper;

    public KiemTraThongTinCoBan(NamedParameterJdbcTemplate jdbc, ObjectMapper mapper) {
        this.jdbc = jdbc;
        this.mapper = mapper;
    }

    public KetQuaKiemTraCoBan kiemTraHoSo(String mappingJson, String formDataJson, String procedureCode) {
        if (mappingJson == null || mappingJson.isBlank()) {
            return new KetQuaKiemTraCoBan(true, List.of());
        }
        AnhXaDienSan mapping;
        JsonNode form;
        try {
            mapping = mapper.readValue(mappingJson, AnhXaDienSan.class);
            form = mapper.readTree(formDataJson == null || formDataJson.isBlank() ? "{}" : formDataJson);
        } catch (JacksonException e) {
            throw new IllegalStateException("Lỗi đọc dữ liệu tờ khai hoặc ánh xạ: " + procedureCode, e);
        }
        return kiemTraHoSo(mapping, form, null, procedureCode);
    }

    public KetQuaKiemTraCoBan kiemTraHoSo(AnhXaDienSan mapping, JsonNode form,
                                            Map<String, Map<String, Object>> preloadedCongDans) {
        return kiemTraHoSo(mapping, form, preloadedCongDans, null);
    }

    public KetQuaKiemTraCoBan kiemTraHoSo(AnhXaDienSan mapping, JsonNode form,
                                            Map<String, Map<String, Object>> preloadedCongDans,
                                            String procedureCode) {
        if (mapping == null || mapping.subjects() == null) {
            return new KetQuaKiemTraCoBan(true, List.of());
        }
        Subject primary = findPrimarySubject(mapping);
        if (primary == null) {
            return new KetQuaKiemTraCoBan(true, List.of());
        }

        String cccd = GiaTriDanCu.normalize("CODE", form == null ? null : form.get(primary.idKey()));
        if (cccd == null) {
            return new KetQuaKiemTraCoBan(false, List.of("Số CCCD (chưa nhập)"));
        }

        Map<String, Object> rec = lookupCongDan(cccd, preloadedCongDans);
        if (rec == null) {
            return new KetQuaKiemTraCoBan(false, List.of("Số CCCD (không tồn tại trong dữ liệu dân cư)"));
        }

        boolean skipPhoneCheck = "TAM_VANG".equalsIgnoreCase(procedureCode);
        Set<String> mismatches = new LinkedHashSet<>();
        if (primary.fields() != null) {
            for (Field f : primary.fields()) {
                if (!Cond.holds(f.when(), form) || f.column() == null) {
                    continue;
                }
                String col = f.column().toUpperCase(Locale.ROOT);
                if ("HO_TEN".equals(col)) {
                    if (!GiaTriDanCu.same("TEXT", form == null ? null : form.get(f.key()), rec.get("ho_ten"))) {
                        mismatches.add("Họ và tên");
                    }
                } else if (!skipPhoneCheck && "SO_DIEN_THOAI".equals(col)) {
                    if (!GiaTriDanCu.same("CODE", form == null ? null : form.get(f.key()), rec.get("so_dien_thoai"))) {
                        mismatches.add("Số điện thoại");
                    }
                }
            }
        }
        return new KetQuaKiemTraCoBan(mismatches.isEmpty(), List.copyOf(mismatches));
    }

    public KetQuaKiemTraCoBan kiemTraTaiKhoan(String citizenId, String fullName, String phone,
                                                Map<String, Object> preloadedCongDan) {
        String cccd = GiaTriDanCu.normalize("CODE", citizenId);
        if (cccd == null) {
            return new KetQuaKiemTraCoBan(false, List.of("Số CCCD (chưa nhập)"));
        }
        Map<String, Object> rec = preloadedCongDan != null ? preloadedCongDan : queryCongDan(cccd);
        if (rec == null) {
            return new KetQuaKiemTraCoBan(false, List.of("Số CCCD (không tồn tại trong dữ liệu dân cư)"));
        }

        Set<String> mismatches = new LinkedHashSet<>();
        if (!GiaTriDanCu.same("TEXT", fullName, rec.get("ho_ten"))) {
            mismatches.add("Họ và tên");
        }
        if (!GiaTriDanCu.same("CODE", phone, rec.get("so_dien_thoai"))) {
            mismatches.add("Số điện thoại");
        }
        return new KetQuaKiemTraCoBan(mismatches.isEmpty(), List.copyOf(mismatches));
    }

    private Map<String, Object> lookupCongDan(String cccd, Map<String, Map<String, Object>> preloaded) {
        if (preloaded != null) {
            return preloaded.get(cccd);
        }
        return queryCongDan(cccd);
    }

    private Map<String, Object> queryCongDan(String cccd) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT SO_CCCD, HO_TEN, SO_DIEN_THOAI FROM CONG_DAN WHERE SO_CCCD = :cccd",
                Map.of("cccd", cccd));
        return rows.isEmpty() ? null : rows.get(0);
    }

    private static Subject findPrimarySubject(AnhXaDienSan mapping) {
        for (Subject s : mapping.subjects()) {
            String src = s.source() == null || s.source().isBlank()
                    ? "CONG_DAN"
                    : s.source().toUpperCase(Locale.ROOT);
            if (s.self() && "CONG_DAN".equals(src)) {
                return s;
            }
        }
        return null;
    }
}
