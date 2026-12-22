/** Chuẩn hóa và so sánh giá trị chuỗi với dữ liệu dân cư (TEXT, CODE, ADDRESS_TEXT). */
package vn.tthc.officer.service;

import java.text.Normalizer;
import java.util.Locale;

public final class GiaTriDanCu {

    private GiaTriDanCu() {}

    public static boolean isEmpty(String value) {
        return value == null || value.isBlank();
    }

    public static boolean same(String type, String a, String b) {
        String x = normalize(type, a);
        String y = normalize(type, b);
        return x != null && x.equals(y);
    }

    public static String normalize(String type, String value) {
        if (isEmpty(value)) {
            return null;
        }
        return switch (type) {
            case "TEXT" -> text(value);
            case "ADDRESS_TEXT" -> text(value).replaceAll("[,.;-]", " ").replaceAll("\\s+", " ").trim();
            default -> value.trim();
        };
    }

    private static String text(String s) {
        // Đưa dấu thanh về cuối tiếng để hai kiểu đặt dấu (Hoà/Hòa, Thuý/Thúy) so khớp như nhau.
        String toneLast = Normalizer.normalize(s, Normalizer.Form.NFD)
                .replaceAll("([\\u0300\\u0301\\u0303\\u0309\\u0323])([\\p{L}\\p{M}]+)", "$2$1");
        return Normalizer.normalize(toneLast, Normalizer.Form.NFC).trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }
}
