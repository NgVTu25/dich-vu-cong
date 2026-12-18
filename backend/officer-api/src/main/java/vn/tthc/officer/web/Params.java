/* Kiểm tra tham số chung phía cán bộ (DD-API-OFF-001 › QuyUocChung: id UUID, phân trang). */
package vn.tthc.officer.web;

import java.util.Map;
import java.util.UUID;
import org.springframework.context.MessageSource;
import org.springframework.http.HttpStatus;

public final class Params {

    private Params() {
    }

    public static UUID uuid(String id, String what) {
        try {
            return UUID.fromString(id);
        } catch (IllegalArgumentException | NullPointerException e) {
            throw ApiException.of(HttpStatus.NOT_FOUND, "MSG-E010", what);
        }
    }

    public static int intParam(String raw, int def, int min, int max, String key, String label,
                               Map<String, String> fields, MessageSource messages) {
        if (raw == null || raw.isBlank()) return def;
        try {
            int v = Integer.parseInt(raw.trim());
            if (v >= min && v <= max) return v;
        } catch (NumberFormatException ignored) {
        }
        fields.put(key, messages.getMessage("MSG-E002", new Object[] {label}, ApiExceptionHandler.VI));
        return def;
    }

    public static <E extends Enum<E>> E enumParam(String raw, E def, java.util.Set<E> allowed, Class<E> type, String key,
                                                  String label, Map<String, String> fields, MessageSource messages) {
        if (raw == null || raw.isBlank()) return def;
        try {
            E v = Enum.valueOf(type, raw.trim());
            if (allowed.contains(v)) return v;
        } catch (IllegalArgumentException ignored) {
        }
        fields.put(key, messages.getMessage("MSG-E002", new Object[] {label}, ApiExceptionHandler.VI));
        return def;
    }

    public record PageResult<T>(java.util.List<T> items, int page, int size, long totalItems, int totalPages) {
        public static <T> PageResult<T> of(java.util.List<T> items, int page, int size, long total) {
            return new PageResult<>(items, page, size, total, (int) ((total + size - 1) / size));
        }
    }
}
