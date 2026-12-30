/* Đọc tệp đính kèm từ SeaweedFS qua S3 API. */
package vn.tthc.officer.tep;

import java.io.InputStream;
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
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import vn.tthc.officer.common.LuuTruS3Exception;
import vn.tthc.officer.config.TthcProperties;

@Service
public class LuuTruS3Service {

    private static final Logger log = LoggerFactory.getLogger(LuuTruS3Service.class);

    private final S3Client s3;
    private final String bucket;

    public LuuTruS3Service(TthcProperties props) {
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
                .overrideConfiguration(c -> c.apiCallTimeout(Duration.ofSeconds(30))
                        .apiCallAttemptTimeout(Duration.ofSeconds(10)))
                .build();
    }

    /** Trả luồng để không nạp cả tệp vào bộ nhớ; người gọi đóng luồng. */
    public InputStream doc(String key) {
        try {
            return s3.getObject(b -> b.bucket(bucket).key(key));
        } catch (SdkException e) {
            log.error("storage.get.failed key={}", key); // khóa chỉ gồm ID; stacktrace do ApiExceptionHandler ghi
            throw new LuuTruS3Exception("Không đọc được đối tượng " + key, e);
        }
    }
}
