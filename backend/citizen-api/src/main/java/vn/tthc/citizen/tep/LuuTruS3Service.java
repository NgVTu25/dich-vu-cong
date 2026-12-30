/* Lưu tệp đính kèm lên SeaweedFS qua S3 API; tự tạo bucket ở lần ghi đầu tiên. */
package vn.tthc.citizen.tep;

import java.io.InputStream;
import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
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
import software.amazon.awssdk.services.s3.model.S3Object;
import vn.tthc.citizen.common.LuuTruS3Exception;
import vn.tthc.citizen.config.TthcProperties;

@Service
public class LuuTruS3Service {

    private static final Logger log = LoggerFactory.getLogger(LuuTruS3Service.class);

    private final S3Client s3;
    private final String bucket;
    private volatile boolean bucketReady;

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

    public void ghi(String key, byte[] content, String contentType) {
        damBaoBucketTonTai();
        try {
            s3.putObject(b -> b.bucket(bucket).key(key).contentType(contentType), RequestBody.fromBytes(content));
        } catch (SdkException e) {
            throw new LuuTruS3Exception("Không ghi được đối tượng " + key, e);
        }
    }

    /** Trả luồng để không nạp cả tệp vào bộ nhớ; người gọi đóng luồng. */
    public InputStream doc(String key) {
        try {
            return s3.getObject(b -> b.bucket(bucket).key(key));
        } catch (SdkException e) {
            throw new LuuTruS3Exception("Không đọc được đối tượng " + key, e);
        }
    }

    public void xoa(String key) {
        try {
            s3.deleteObject(b -> b.bucket(bucket).key(key));
        } catch (SdkException e) {
            throw new LuuTruS3Exception("Không xóa được đối tượng " + key, e);
        }
    }

    /** Khóa của các tệp hồ sơ được ghi lên kho trước thời điểm cho trước. */
    public List<String> layKhoaGhiTruoc(Instant thoiDiem) {
        damBaoBucketTonTai();
        try {
            return s3.listObjectsV2Paginator(b -> b.bucket(bucket).prefix("applications/")).contents().stream()
                    .filter(o -> o.lastModified().isBefore(thoiDiem)).map(S3Object::key).toList();
        } catch (SdkException e) {
            throw new LuuTruS3Exception("Không liệt kê được đối tượng", e);
        }
    }

    public void damBaoBucketTonTai() {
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
                throw new LuuTruS3Exception("Không kiểm tra/tạo được bucket " + bucket, e);
            }
        }
    }
}
