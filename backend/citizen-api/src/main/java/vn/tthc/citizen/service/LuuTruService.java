/* Lưu tệp đính kèm lên SeaweedFS qua S3 API; tự tạo bucket ở lần ghi đầu tiên (DD-API-CIT-004 › LuuTruService). */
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

@Service
public class LuuTruService {

    private static final Logger log = LoggerFactory.getLogger(LuuTruService.class);

    private final S3Client s3;
    private final String bucket;
    private volatile boolean bucketReady;

    public LuuTruService(TthcProperties props) {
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

    public void put(String key, byte[] content, String contentType) {
        ensureBucket();
        try {
            s3.putObject(b -> b.bucket(bucket).key(key).contentType(contentType), RequestBody.fromBytes(content));
        } catch (SdkException e) {
            throw new LuuTruException("Không ghi được đối tượng " + key, e);
        }
    }

    public byte[] get(String key) {
        try {
            return s3.getObjectAsBytes(b -> b.bucket(bucket).key(key)).asByteArray();
        } catch (SdkException e) {
            throw new LuuTruException("Không đọc được đối tượng " + key, e);
        }
    }

    public void delete(String key) {
        try {
            s3.deleteObject(b -> b.bucket(bucket).key(key));
        } catch (SdkException e) {
            throw new LuuTruException("Không xóa được đối tượng " + key, e);
        }
    }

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
                    if (e.statusCode() != 404) {
                        throw e;
                    }
                    s3.createBucket(b -> b.bucket(bucket));
                    log.info("storage.bucketCreated bucket={}", bucket);
                }
                bucketReady = true;
            } catch (SdkException e) {
                throw new LuuTruException("Không kiểm tra/tạo được bucket " + bucket, e);
            }
        }
    }
}
