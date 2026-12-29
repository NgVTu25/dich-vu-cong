/** Chuẩn hóa và so sánh giá trị chuỗi với dữ liệu dân cư (TEXT, CODE, ADDRESS_TEXT). */
package vn.tthc.officer.doichieu;

import java.text.Normalizer;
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
            case "ADDRESS_TEXT" -> chuanHoaChuoi(giaTri).replaceAll("[,.;-]", " ").replaceAll("\\s+", " ").trim();
            default -> giaTri.trim();
        };
    }

    private static String chuanHoaChuoi(String chuoi) {
        // Đưa dấu thanh về cuối tiếng để hai kiểu đặt dấu (Hoà/Hòa, Thuý/Thúy) so khớp như nhau.
        String dauOCuoi = Normalizer.normalize(chuoi, Normalizer.Form.NFD)
                .replaceAll("([\\u0300\\u0301\\u0303\\u0309\\u0323])([\\p{L}\\p{M}]+)", "$2$1");
        return Normalizer.normalize(dauOCuoi, Normalizer.Form.NFC).replaceAll("(?U)\\s+", " ").trim().toLowerCase(Locale.ROOT);
    }
}
