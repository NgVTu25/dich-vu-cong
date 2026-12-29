/* Lỗi khi gọi kho lưu trữ S3 (SeaweedFS). */
package vn.tthc.officer.common;

public class LuuTruS3Exception extends RuntimeException {

    public LuuTruS3Exception(String message, Throwable cause) {
        super(message, cause);
    }
}
