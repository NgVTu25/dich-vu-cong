/* Giá trị của bản ghi đọc bằng queryForList và chuỗi hiển thị cho cán bộ (DD-API-OFF-003). */
package vn.tthc.officer.service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;
import tools.jackson.databind.JsonNode;

final class HienThiDanCu {

    private static final DateTimeFormatter DMY = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private HienThiDanCu() {
    }

    static Object column(Map<String, Object> row, String name) {
        String key = name.toLowerCase(Locale.ROOT);
        return switch (key) {
            case "dia_chi_thuong_tru_day_du" -> join(row, "dia_chi_thuong_tru", "ten_xa_thuong_tru", "ten_tinh_thuong_tru");
            case "dia_chi_hien_tai_day_du" -> join(row, "dia_chi_hien_tai", "ten_xa_hien_tai", "ten_tinh_hien_tai");
            case "dia_chi_ho_day_du" -> join(row, "dia_chi_chi_tiet", "ten_xa", "ten_tinh");
            default -> {
                if (!row.containsKey(key)) throw new IllegalStateException("Cột không có trong bản ghi nguồn: " + name);
                yield row.get(key);
            }
        };
    }

    private static String join(Map<String, Object> row, String... cols) {
        StringBuilder sb = new StringBuilder();
        for (String c : cols) {
            Object v = row.get(c);
            if (v != null && !v.toString().isBlank()) {
                if (!sb.isEmpty()) sb.append(", ");
                sb.append(v.toString().trim());
            }
        }
        return sb.isEmpty() ? null : sb.toString();
    }

    static String registry(Map<String, Object> row, String column, String type) {
        Object v = column(row, column);
        if (v == null) return null;
        if ("DATE".equals(type)) return date(GiaTriDanCu.normalize("DATE", v));
        String lower = column.toLowerCase(Locale.ROOT);
        if (lower.startsWith("ma_tinh") || lower.startsWith("ma_xa")) {
            String nameCol = "ten_" + lower.substring(3);
            Object name = row.get(nameCol);
            return name == null ? v.toString() : v + " – " + name;
        }
        return v.toString();
    }

    static String submitted(JsonNode value, String type) {
        if (GiaTriDanCu.isEmpty(value)) return null;
        String raw = value.isNumber() ? GiaTriDanCu.normalize("CODE", value) : value.asString();
        if ("DATE".equals(type) || "WITHIN_HEAD_TERM".equals(type)) {
            String d = date(GiaTriDanCu.normalize("DATE", value));
            return d == null ? raw : d;
        }
        return raw;
    }

    static String formatDate(Object raw) {
        return raw == null ? null : date(GiaTriDanCu.normalize("DATE", raw));
    }

    static String date(String iso) {
        if (iso == null || !iso.matches("\\d{4}-\\d{2}-\\d{2}")) return null;
        return LocalDate.parse(iso).format(DMY);
    }
}
