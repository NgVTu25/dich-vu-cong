/** Chuẩn hóa và so sánh giá trị chuỗi với dữ liệu dân cư (TEXT, CODE, DATE, ADDRESS_TEXT). */
package vn.tthc.officer.doichieu;

import java.text.Normalizer;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Locale;

public final class GiaTriDanCu {

    private GiaTriDanCu() {}

    public static boolean laRong(String giaTri) {
        return giaTri == null || giaTri.isBlank();
    }

    public static boolean giongNhau(String kieu, String a, String b) {
        String x = chuanHoa(kieu, a);
        String y = chuanHoa(kieu, b);
        return x != null && x.equals(y);
    }

    public static String chuanHoa(String kieu, String giaTri) {
        if (laRong(giaTri)) {
            return null;
        }
        return switch (kieu) {
            case "TEXT" -> chuanHoaChuoi(giaTri);
            case "DATE" -> chuanHoaNgay(giaTri.trim());
            case "ADDRESS_TEXT" -> chuanHoaChuoi(giaTri).replaceAll("[,.;-]", " ").replaceAll("\\s+", " ").trim();
            default -> giaTri.trim();
        };
    }

    /** Về yyyy-MM-dd theo giờ Việt Nam; không đọc được thì giữ nguyên để ra "Lệch". */
    private static String chuanHoaNgay(String ngay) {
        try {
            if (ngay.contains("T")) {
                return OffsetDateTime.parse(ngay).atZoneSameInstant(ZoneId.of("Asia/Ho_Chi_Minh")).toLocalDate().toString();
            }
            return ngay.contains("/") ? LocalDate.parse(ngay, DateTimeFormatter.ofPattern("dd/MM/yyyy")).toString() : ngay;
        } catch (DateTimeParseException e) {
            return ngay;
        }
    }

    private static String chuanHoaChuoi(String chuoi) {
        // Đưa dấu thanh về cuối tiếng để hai kiểu đặt dấu (Hoà/Hòa, Thuý/Thúy) so khớp như nhau.
        String dauOCuoi = Normalizer.normalize(chuoi, Normalizer.Form.NFD)
                .replaceAll("([\\u0300\\u0301\\u0303\\u0309\\u0323])([\\p{L}\\p{M}]+)", "$2$1");
        return Normalizer.normalize(dauOCuoi, Normalizer.Form.NFC).replaceAll("(?U)\\s+", " ").trim().toLowerCase(Locale.ROOT);
    }
}
