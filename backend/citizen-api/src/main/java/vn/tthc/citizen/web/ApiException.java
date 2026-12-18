/*
 * Lỗi nghiệp vụ kèm mã HTTP, được ApiExceptionHandler đổi thành JSON. Tạo bằng of(MSG-ID): nội dung lấy từ
 * messages.properties. Các factory theo chuỗi (badRequest…) là cách cũ.
 */
package vn.tthc.citizen.web;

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

    public ApiException(HttpStatus status, String message) {
        this(status, null, message, null, new Object[0]);
    }

    public static ApiException of(HttpStatus status, String code, Object... args) {
        return new ApiException(status, code, code, null, args);
    }

    public static ApiException invalidFields(Map<String, String> fields) {
        return new ApiException(HttpStatus.BAD_REQUEST, "MSG-E006", "MSG-E006", fields, new Object[0]);
    }

    public ApiException withFields(Map<String, String> fields) {
        return new ApiException(status, code, getMessage(), fields, args);
    }

    public HttpStatus getStatus() { return status; }
    public String getCode() { return code; }
    public Object[] getArgs() { return args; }
    public Map<String, String> getFields() { return fields; }

    public static ApiException badRequest(String msg) { return new ApiException(HttpStatus.BAD_REQUEST, msg); }
    public static ApiException unauthorized(String msg) { return new ApiException(HttpStatus.UNAUTHORIZED, msg); }
    public static ApiException forbidden(String msg) { return new ApiException(HttpStatus.FORBIDDEN, msg); }
    public static ApiException notFound(String msg) { return new ApiException(HttpStatus.NOT_FOUND, msg); }
    public static ApiException conflict(String msg) { return new ApiException(HttpStatus.CONFLICT, msg); }
}
