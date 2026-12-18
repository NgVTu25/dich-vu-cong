/*
 * Trả lỗi theo một định dạng JSON thống nhất: {status, error, code, message, fields?, timestamp} (DD-API-CIT-001 ›
 * XuLyLoi_Log). Không bao giờ trả stacktrace cho client.
 */
package vn.tthc.citizen.web;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.MessageSource;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.transaction.TransactionTimedOutException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import vn.tthc.citizen.service.LuuTruException;

@RestControllerAdvice
public class ApiExceptionHandler {

    public static final Locale VI = Locale.forLanguageTag("vi");
    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    private final MessageSource messages;

    public ApiExceptionHandler(MessageSource messages) {
        this.messages = messages;
    }

    @ExceptionHandler(ApiException.class)
    ResponseEntity<Map<String, Object>> handleApi(ApiException ex) {
        String message = ex.getCode() == null ? ex.getMessage() : messages.getMessage(ex.getCode(), ex.getArgs(), VI);
        return body(ex.getStatus(), ex.getCode(), message, ex.getFields());
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<Map<String, Object>> handleUnreadable(HttpMessageNotReadableException ex) {
        log.debug("Request body không đọc được: {}", ex.getClass().getSimpleName());
        return coded(HttpStatus.BAD_REQUEST, "MSG-E006", null);
    }

    @ExceptionHandler(LuuTruException.class)
    ResponseEntity<Map<String, Object>> handleStorage(LuuTruException ex) {
        log.error("Lỗi kho lưu trữ", ex);
        return coded(HttpStatus.SERVICE_UNAVAILABLE, "MSG-E999", null);
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    ResponseEntity<Map<String, Object>> handleTooLarge(MaxUploadSizeExceededException ex) {
        log.debug("Tệp vượt ngưỡng multipart");
        return body(HttpStatus.BAD_REQUEST, "MSG-E013", messages.getMessage("MSG-E013", new Object[] {"10 MB"}, VI), null);
    }

    @ExceptionHandler({QueryTimeoutException.class, TransactionTimedOutException.class})
    ResponseEntity<Map<String, Object>> handleTimeout(Exception ex) {
        log.error("Timeout CSDL", ex);
        return coded(HttpStatus.SERVICE_UNAVAILABLE, "MSG-E999", null);
    }

    @ExceptionHandler(DataAccessException.class)
    ResponseEntity<Map<String, Object>> handleDataAccess(DataAccessException ex) {
        log.error("Lỗi CSDL", ex);
        return coded(HttpStatus.INTERNAL_SERVER_ERROR, "MSG-E999", null);
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<?> handleUnexpected(Exception ex) {
        if (ex instanceof ErrorResponse er) {
            return ResponseEntity.status(er.getStatusCode()).body(er.getBody());
        }
        log.error("Lỗi không lường trước", ex);
        return coded(HttpStatus.INTERNAL_SERVER_ERROR, "MSG-E999", null);
    }

    private ResponseEntity<Map<String, Object>> coded(HttpStatus status, String code, Map<String, String> fields) {
        return body(status, code, messages.getMessage(code, null, VI), fields);
    }

    private ResponseEntity<Map<String, Object>> body(HttpStatus status, String code, String message,
                                                     Map<String, String> fields) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status", status.value());
        body.put("error", status.getReasonPhrase());
        if (code != null) {
            body.put("code", code);
        }
        body.put("message", message);
        if (fields != null) {
            body.put("fields", fields);
        }
        body.put("timestamp", Instant.now().toString());
        return ResponseEntity.status(status).body(body);
    }
}
