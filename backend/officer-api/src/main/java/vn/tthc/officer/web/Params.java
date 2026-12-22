/** Kiểm tra tham số chung phía cán bộ (phân trang, enum). */
package vn.tthc.officer.web;

import java.util.Locale;
import java.util.Map;
import org.springframework.context.MessageSource;

public final class Params {

    static final Locale VI = Locale.forLanguageTag("vi");

    private Params() {}

    public static int intParam(String raw, int def, int min, int max, String key, String label,
                               Map<String, String> fields, MessageSource messages) {
        if (raw == null || raw.isBlank()) return def;
        try {
            int v = Integer.parseInt(raw.trim());
            if (v >= min && v <= max) return v;
        } catch (NumberFormatException ignored) {
        }
        fields.put(key, messages.getMessage("MSG-E002", new Object[] {label}, VI));
        return def;
    }

    public static <E extends Enum<E>> E enumParam(String raw, E def, Class<E> type, String key,
                                                  String label, Map<String, String> fields, MessageSource messages) {
        if (raw == null || raw.isBlank()) return def;
        try {
            return Enum.valueOf(type, raw.trim());
        } catch (IllegalArgumentException ignored) {
        }
        fields.put(key, messages.getMessage("MSG-E002", new Object[] {label}, VI));
        return def;
    }
}
