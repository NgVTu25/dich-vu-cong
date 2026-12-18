/*
 * Chuyển giá trị dữ liệu dân cư sang giá trị tờ khai và chuẩn hóa để so sánh (DD-API-CIT-010 › QuyUocChung mục 3).
 * Lớp thuần, không truy cập CSDL.
 */
package vn.tthc.officer.service;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.JsonNodeFactory;
import tools.jackson.databind.node.JsonNodeType;

public final class GiaTriDanCu {

    public static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final DateTimeFormatter DMY = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final JsonNodeFactory F = JsonNodeFactory.instance;
    private static final String INVALID = "\u0000invalid";

    private GiaTriDanCu() {
    }

    public static JsonNode prefillValue(String type, Object raw) {
        if (raw == null) {
            return null;
        }
        return switch (type) {
            case "DATE" -> {
                LocalDate d = raw instanceof java.sql.Date sd ? sd.toLocalDate()
                        : raw instanceof LocalDate ld ? ld : LocalDate.parse(raw.toString());
                yield F.stringNode(d + "T00:00:00+07:00");
            }
            case "CODE" -> raw instanceof Integer i ? F.numberNode(i) : F.stringNode(raw.toString());
            default -> F.stringNode(raw.toString());
        };
    }

    public static boolean isEmpty(JsonNode node) {
        if (node == null || node.isNull() || node.getNodeType() == JsonNodeType.MISSING) return true;
        if (node.isString()) return node.asString().trim().isEmpty();
        if ((node.isArray() || node.isObject())) return node.isEmpty();
        return false;
    }

    public static boolean same(String type, Object a, Object b) {
        String x = normalize(type, a);
        String y = normalize(type, b);
        return x != null && x.equals(y);
    }

    public static String normalize(String type, Object value) {
        String s = plain(value);
        if (s == null || s.trim().isEmpty()) {
            return null;
        }
        return switch (type) {
            case "TEXT" -> text(s);
            case "ADDRESS_TEXT" -> text(s).replaceAll("[,.;-]", " ").replaceAll("\\s+", " ").trim();
            case "DATE" -> date(s.trim());
            default -> s.trim();
        };
    }

    private static String plain(Object value) {
        if (value == null) return null;
        if (value instanceof JsonNode n) {
            if (n.isNull() || n.getNodeType() == JsonNodeType.MISSING || n.isArray() || n.isObject()) return null;
            if (n.isNumber()) return number(n.decimalValue());
            return n.asString();
        }
        if (value instanceof Number num) return number(new BigDecimal(num.toString()));
        return value.toString();
    }

    private static String number(BigDecimal d) {
        BigDecimal s = d.stripTrailingZeros();
        return s.scale() <= 0 ? s.toBigInteger().toString() : s.toPlainString();
    }

    private static String text(String s) {
        return Normalizer.normalize(s, Normalizer.Form.NFC).trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }

    private static String date(String s) {
        try {
            if (s.matches("\\d{4}-\\d{2}-\\d{2}")) return LocalDate.parse(s).toString();
            if (s.matches("\\d{2}/\\d{2}/\\d{4}")) return LocalDate.parse(s, DMY).toString();
            return OffsetDateTime.parse(s).atZoneSameInstant(ZONE).toLocalDate().toString();
        } catch (DateTimeParseException e) {
            return INVALID + s;
        }
    }
}
