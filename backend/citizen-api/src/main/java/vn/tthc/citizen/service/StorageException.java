package vn.tthc.citizen.service;

/** Lỗi khi gọi kho lưu trữ S3 (SeaweedFS). Lớp gọi tự quyết định cách báo lỗi ra ngoài. */
public class StorageException extends RuntimeException {

    public StorageException(String message, Throwable cause) {
        super(message, cause);
    }
}
