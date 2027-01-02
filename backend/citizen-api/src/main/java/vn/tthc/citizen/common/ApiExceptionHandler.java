/* Chuẩn hóa phản hồi lỗi JSON {status, error, code?, message, fields?, timestamp}. */
package vn.tthc.citizen.common;

import java.sql.SQLException;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import org.apache.tomcat.util.http.fileupload.impl.SizeLimitExceededException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.context.MessageSource;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.jdbc.CannotGetJdbcConnectionException;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.transaction.TransactionTimedOutException;
import org.springframework.web.ErrorResponse;
import org.springframework.validation.BindException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

@RestControllerAdvice
public class ApiExceptionHandler {

    private static final Locale VI = Locale.forLanguageTag("vi");
    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);
    private final MessageSource messages;

    public ApiExceptionHandler(MessageSource messages) { this.messages = messages; }

    @ExceptionHandler(ApiException.class)
    ResponseEntity<Map<String, Object>> xuLyLoiNghiepVu(ApiException ex) {
        String message = ex.layMaLoi() == null ? ex.getMessage() : messages.getMessage(ex.layMaLoi(), ex.layThamSo(), VI);
        return taoPhanHoi(ex.layTrangThai(), ex.layMaLoi(), message, ex.layLoiTruong());
    }

    /** Lỗi từ @Valid: nội dung lấy trong messages.properties theo tên ràng buộc (Min, Max, Pattern, typeMismatch). */
    @ExceptionHandler(BindException.class)
    ResponseEntity<Map<String, Object>> xuLyThamSoSai(BindException ex) {
        Map<String, String> loiTruong = new LinkedHashMap<>();
        ex.getFieldErrors().forEach(loi -> loiTruong.putIfAbsent(loi.getField(), messages.getMessage(loi, VI)));
        return xuLyLoiNghiepVu(ApiException.duLieuKhongHopLe(loiTruong));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<Map<String, Object>> xuLyDuLieuKhongDocDuoc() {
        return taoPhanHoiTheoMa(HttpStatus.BAD_REQUEST, "MSG-E006");
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    ResponseEntity<Map<String, Object>> xuLyTepQuaLon(MaxUploadSizeExceededException ex) {
        // Spring gộp lỗi vượt tổng và vượt từng tệp; chỉ nguyên nhân gốc của Tomcat phân biệt được.
        if (ex.getMostSpecificCause() instanceof SizeLimitExceededException) {
            return xuLyLoiNghiepVu(ApiException.tao(HttpStatus.BAD_REQUEST, "MSG-E052", "25 MB"));
        }
        return xuLyLoiNghiepVu(ApiException.tao(HttpStatus.BAD_REQUEST, "MSG-E013", "10 MB"));
    }

    @ExceptionHandler(LuuTruS3Exception.class)
    ResponseEntity<Map<String, Object>> xuLyLoiLuuTru(LuuTruS3Exception ex) {
        log.error("Lỗi kho lưu trữ", ex);
        return taoPhanHoiTheoMa(HttpStatus.SERVICE_UNAVAILABLE, "MSG-E999");
    }

    // Timeout là lỗi tạm thời nên trả 503; TransactionTimedOutException không phải DataAccessException.
    @ExceptionHandler({QueryTimeoutException.class, TransactionTimedOutException.class,
            CannotCreateTransactionException.class, CannotGetJdbcConnectionException.class})
    ResponseEntity<Map<String, Object>> xuLyCsdlBan(Exception ex) {
        log.error("CSDL quá thời gian chờ hoặc hết kết nối", ex);
        return taoPhanHoiTheoMa(HttpStatus.SERVICE_UNAVAILABLE, "MSG-E999");
    }

    @ExceptionHandler(DataAccessException.class)
    ResponseEntity<Map<String, Object>> xuLyLoiCsdl(DataAccessException ex) {
        // Dữ liệu gửi lên có ký tự NUL, PostgreSQL không lưu được (22021: chuỗi, 22P05: JSON).
        if (ex.getMostSpecificCause() instanceof SQLException loi && String.valueOf(loi.getSQLState()).matches("22021|22P05")) {
            return taoPhanHoiTheoMa(HttpStatus.BAD_REQUEST, "MSG-E006");
        }
        log.error("Lỗi CSDL", ex);
        return taoPhanHoiTheoMa(HttpStatus.INTERNAL_SERVER_ERROR, "MSG-E999");
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<?> xuLyLoiHeThong(Exception ex) {
        if (ex instanceof ErrorResponse er) return ResponseEntity.status(er.getStatusCode()).body(er.getBody());
        log.error("Lỗi không lường trước", ex);
        return taoPhanHoiTheoMa(HttpStatus.INTERNAL_SERVER_ERROR, "MSG-E999");
    }

    private ResponseEntity<Map<String, Object>> taoPhanHoiTheoMa(HttpStatus status, String code) {
        return taoPhanHoi(status, code, messages.getMessage(code, null, VI), null);
    }

    private ResponseEntity<Map<String, Object>> taoPhanHoi(HttpStatus status, String code, String message,
                                                           Map<String, String> fields) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status", status.value());
        body.put("error", status.getReasonPhrase());
        if (code != null) body.put("code", code);
        body.put("message", message);
        if (fields != null) body.put("fields", fields);
        body.put("timestamp", Instant.now().toString());
        if (status.is5xxServerError()) body.put("traceId", MDC.get("traceId"));
        return ResponseEntity.status(status).body(body);
    }
}
