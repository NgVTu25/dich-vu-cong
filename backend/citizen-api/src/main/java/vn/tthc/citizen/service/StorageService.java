package vn.tthc.citizen.service;

import java.net.URI;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.checksums.RequestChecksumCalculation;
import software.amazon.awssdk.core.checksums.ResponseChecksumValidation;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.S3Exception;
import vn.tthc.citizen.config.TthcProperties;

/**
 * Lưu tệp đính kèm lên SeaweedFS qua S3 API (DD-API-CIT-004 › StorageService).
 *
 * <p>SeaweedFS nói "tiếng" S3 giống Amazon S3, nên dùng được AWS SDK. Khác biệt cần cấu hình:
 * <ul>
 *   <li>{@code endpointOverride}: trỏ về máy chủ SeaweedFS thay vì amazonaws.com;</li>
 *   <li>{@code forcePathStyle}: gọi http://host:8333/bucket/key thay vì http://bucket.host/key;</li>
 *   <li>checksum chỉ khi bắt buộc: bản SDK mới mặc định gửi CRC32 mà một số bản SeaweedFS chưa hỗ trợ.</li>
 * </ul>
 * Trình duyệt không bao giờ gọi thẳng SeaweedFS: mọi tệp đi qua citizen-api để kiểm tra quyền.
 */
@Service
public class StorageService {

    private static final Logger log = LoggerFactory.getLogger(StorageService.class);

    private final S3Client s3;
    private final String bucket;
    /** Đã kiểm tra/tạo bucket chưa (mỗi tiến trình chỉ làm 1 lần). */
    private volatile boolean bucketReady;

    public StorageService(TthcProperties props) {
        TthcProperties.Storage cfg = props.storage();
        this.bucket = cfg.bucket();
        this.s3 = S3Client.builder()
                .endpointOverride(URI.create(cfg.endpoint()))
                .region(Region.of(cfg.region()))
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(cfg.accessKey(), cfg.secretKey())))
                .forcePathStyle(true)
                .requestChecksumCalculation(RequestChecksumCalculation.WHEN_REQUIRED)
                .responseChecksumValidation(ResponseChecksumValidation.WHEN_REQUIRED)
                .overrideConfiguration(c -> c.apiCallTimeout(Duration.ofSeconds(30)))
                .build();
    }

    /** Ghi đối tượng; tự tạo bucket ở lần ghi đầu tiên nếu chưa có. */
    public void put(String key, byte[] content, String contentType) {
        ensureBucket();
        try {
            s3.putObject(b -> b.bucket(bucket).key(key).contentType(contentType), RequestBody.fromBytes(content));
        } catch (SdkException e) {
            throw new StorageException("Không ghi được đối tượng " + key, e);
        }
    }

    /** Đọc toàn bộ nội dung đối tượng (tệp tối đa 10 MB nên đọc vào bộ nhớ được). */
    public byte[] get(String key) {
        try {
            return s3.getObjectAsBytes(b -> b.bucket(bucket).key(key)).asByteArray();
        } catch (SdkException e) {
            throw new StorageException("Không đọc được đối tượng " + key, e);
        }
    }

    /** Xóa đối tượng; S3 coi xóa đối tượng không tồn tại là thành công. */
    public void delete(String key) {
        try {
            s3.deleteObject(b -> b.bucket(bucket).key(key));
        } catch (SdkException e) {
            throw new StorageException("Không xóa được đối tượng " + key, e);
        }
    }

    /** Kiểm tra bucket, chưa có thì tạo (docker compose không tạo sẵn bucket). */
    public void ensureBucket() {
        if (bucketReady) {
            return;
        }
        synchronized (this) {
            if (bucketReady) {
                return;
            }
            try {
                try {
                    s3.headBucket(b -> b.bucket(bucket));
                } catch (S3Exception e) {
                    // HEAD không có thân phản hồi nên SDK chỉ biết mã 404, không phải lúc nào cũng là NoSuchBucketException
                    if (e.statusCode() != 404) {
                        throw e;
                    }
                    s3.createBucket(b -> b.bucket(bucket));
                    log.info("storage.bucketCreated bucket={}", bucket);
                }
                bucketReady = true;
            } catch (SdkException e) {
                throw new StorageException("Không kiểm tra/tạo được bucket " + bucket, e);
            }
        }
    }
}
