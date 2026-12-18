/* Lỗi khi gọi kho lưu trữ S3 (SeaweedFS). ApiExceptionHandler đổi thành 503 MSG-E999. */
package vn.tthc.citizen.service;

public class LuuTruException extends RuntimeException {

    public LuuTruException(String message, Throwable cause) {
        super(message, cause);
    }
}
