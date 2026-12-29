/* Lỗi nghiệp vụ kèm mã HTTP và mã MSG để ApiExceptionHandler trả JSON thống nhất. */
package vn.tthc.citizen.common;

import java.util.Map;
import org.springframework.http.HttpStatus;

public class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final String code;
    private final Object[] args;
    private final Map<String, String> fields;

    private ApiException(HttpStatus status, String code, String message, Map<String, String> fields, Object[] args) {
        super(message);
        this.status = status;
        this.code = code;
        this.fields = fields;
        this.args = args;
    }

    public static ApiException tao(HttpStatus status, String code, Object... args) {
        return new ApiException(status, code, code, null, args);
    }

    public static ApiException duLieuKhongHopLe(Map<String, String> fields) {
        return new ApiException(HttpStatus.BAD_REQUEST, "MSG-E006", "MSG-E006", fields, new Object[0]);
    }

    /** Lỗi nghiệp vụ có mã riêng nhưng vẫn cần chỉ rõ từng trường. */
    public static ApiException taoKemLoiTruong(HttpStatus status, String code, Map<String, String> fields) {
        return new ApiException(status, code, code, fields, new Object[0]);
    }

    public static ApiException chuaXacThuc(String msg) { return new ApiException(HttpStatus.UNAUTHORIZED, null, msg, null, new Object[0]); }
    public static ApiException khongCoQuyen(String msg) { return new ApiException(HttpStatus.FORBIDDEN, null, msg, null, new Object[0]); }

    public HttpStatus layTrangThai() { return status; }
    public String layMaLoi() { return code; }
    public Object[] layThamSo() { return args; }
    public Map<String, String> layLoiTruong() { return fields; }
}
