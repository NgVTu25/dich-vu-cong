/** Kiểm tra tham số chung phía cán bộ (UUID, phân trang, enum). */
package vn.tthc.officer.common;

import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.context.MessageSource;
import org.springframework.http.HttpStatus;

public final class Params {

    public static final Locale VI = Locale.forLanguageTag("vi");

    private Params() {}

    public static UUID layThamSoUuid(String giaTriTho, String tenDoiTuong) {
        try {
            return UUID.fromString(giaTriTho);
        } catch (IllegalArgumentException | NullPointerException e) {
            throw ApiException.tao(HttpStatus.NOT_FOUND, "MSG-E010", tenDoiTuong);
        }
    }

    public static int layThamSoNguyen(String giaTriTho, int macDinh, int toiThieu, int toiDa, String tenThamSo, String nhan,
                               Map<String, String> loiTruong, MessageSource messages) {
        if (giaTriTho == null || giaTriTho.isBlank()) return macDinh;
        try {
            int giaTri = Integer.parseInt(giaTriTho.trim());
            if (giaTri >= toiThieu && giaTri <= toiDa) return giaTri;
        } catch (NumberFormatException ignored) {
        }
        loiTruong.put(tenThamSo, messages.getMessage("MSG-E002", new Object[] {nhan}, VI));
        return macDinh;
    }

    public static <E extends Enum<E>> E layThamSoEnum(String giaTriTho, E macDinh, Class<E> kieu, String tenThamSo,
                                                  String nhan, Map<String, String> loiTruong, MessageSource messages) {
        if (giaTriTho == null || giaTriTho.isBlank()) return macDinh;
        try {
            return Enum.valueOf(kieu, giaTriTho.trim());
        } catch (IllegalArgumentException ignored) {
        }
        loiTruong.put(tenThamSo, messages.getMessage("MSG-E002", new Object[] {nhan}, VI));
        return macDinh;
    }
}
