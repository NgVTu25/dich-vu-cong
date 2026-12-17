package vn.tthc.officer.service;

import java.net.URI;
import java.time.Duration;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.checksums.RequestChecksumCalculation;
import software.amazon.awssdk.core.checksums.ResponseChecksumValidation;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import vn.tthc.officer.config.TthcProperties;

/**
 * Đọc tệp đính kèm từ SeaweedFS qua S3 API (DD-API-OFF-004). Chép từ citizen-api, phía cán bộ chỉ cần đọc.
 * Trình duyệt không gọi thẳng SeaweedFS: tệp luôn đi qua officer-api để kiểm tra quyền.
 */
@Service
public class StorageService {

    private final S3Client s3;
    private final String bucket;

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

    /** Đọc toàn bộ nội dung đối tượng (tệp tối đa 10 MB). */
    public byte[] get(String key) {
        try {
            return s3.getObjectAsBytes(b -> b.bucket(bucket).key(key)).asByteArray();
        } catch (SdkException e) {
            throw new StorageException("Không đọc được đối tượng " + key, e);
        }
    }
}
