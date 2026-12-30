/* Kiểm thử LuuTruS3Service (officer-api) với SeaweedFS thật trong Docker. */
package vn.tthc.officer.tep;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.utility.MountableFile;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.checksums.RequestChecksumCalculation;
import software.amazon.awssdk.core.checksums.ResponseChecksumValidation;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import vn.tthc.officer.common.LuuTruS3Exception;
import vn.tthc.officer.config.AppConfig;
import vn.tthc.officer.config.TthcProperties;

@SpringJUnitConfig(classes = AppConfig.class, initializers = ConfigDataApplicationContextInitializer.class)
@ActiveProfiles("test")
class LuuTruS3ServiceIT {

    static GenericContainer<?> seaweed;
    static TthcProperties.Storage cfg;
    static String endpoint;
    static S3Client seedClient;
    static LuuTruS3Service storage;

    @BeforeAll
    static void start(@Autowired TthcProperties props, @Value("${testcontainers.seaweedfs-image}") String image)
            throws Exception {
        cfg = props.storage();
        int port = URI.create(cfg.endpoint()).getPort();
        seaweed = new GenericContainer<>(image)
                .withCopyFileToContainer(MountableFile.forHostPath(Path.of("../../infra/s3.json")), "/etc/seaweedfs/s3.json")
                .withCommand("server", "-s3", "-s3.config=/etc/seaweedfs/s3.json", "-s3.port=" + port)
                .withExposedPorts(port)
                .waitingFor(Wait.forListeningPorts(port).withStartupTimeout(Duration.ofMinutes(2)));
        seaweed.start();
        endpoint = "http://" + seaweed.getHost() + ":" + seaweed.getMappedPort(port);
        seedClient = S3Client.builder()
                .endpointOverride(URI.create(endpoint))
                .region(Region.of(cfg.region()))
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(cfg.accessKey(), cfg.secretKey())))
                .forcePathStyle(true)
                .requestChecksumCalculation(RequestChecksumCalculation.WHEN_REQUIRED)
                .responseChecksumValidation(ResponseChecksumValidation.WHEN_REQUIRED)
                .build();
        storage = newService(cfg.secretKey(), cfg.bucket());
        ensureSeedBucket();
    }

    @AfterAll
    static void stop() {
        if (seedClient != null) {
            seedClient.close();
        }
        if (seaweed != null) {
            seaweed.stop();
        }
    }

    private static LuuTruS3Service newService(String secretKey, String targetBucket) {
        return new LuuTruS3Service(new TthcProperties(null, null, new TthcProperties.Storage(
                endpoint, cfg.region(), cfg.accessKey(), secretKey, targetBucket, 1)));
    }

    private static void ensureSeedBucket() throws Exception {
        RuntimeException last = null;
        for (int i = 0; i < 20; i++) {
            try {
                seedClient.createBucket(b -> b.bucket(cfg.bucket()));
                return;
            } catch (RuntimeException e) {
                last = e;
                Thread.sleep(1000);
            }
        }
        throw last != null ? last : new IllegalStateException("SeaweedFS S3 chưa sẵn sàng");
    }

    private static void seed(String key, byte[] content, String contentType) {
        seedClient.putObject(b -> b.bucket(cfg.bucket()).key(key).contentType(contentType),
                RequestBody.fromBytes(content));
    }

    @Test
    void get_existing_object_and_throw_when_missing() throws java.io.IOException {
        byte[] content = "%PDF-1.4 du lieu can bo doc".getBytes(StandardCharsets.UTF_8);
        String key = "applications/off/sample.pdf";
        seed(key, content, "application/pdf");

        assertThat(storage.doc(key).readAllBytes()).isEqualTo(content);
        assertThatThrownBy(() -> storage.doc("khong-ton-tai.pdf")).isInstanceOf(LuuTruS3Exception.class);
    }

    @Test
    void get_empty_object_returns_empty_bytes() throws java.io.IOException {
        String key = "applications/off/empty.bin";
        seed(key, new byte[0], "application/octet-stream");
        assertThat(storage.doc(key).readAllBytes()).isEmpty();
    }

    @Test
    void get_overwritten_and_nested_key_returns_latest_content() throws java.io.IOException {
        String key = "applications/2026/off/to khai cap nhat.pdf";
        byte[] first = "noi dung cu".getBytes(StandardCharsets.UTF_8);
        byte[] latest = "noi dung moi da ghi de".getBytes(StandardCharsets.UTF_8);

        seed(key, first, "application/pdf");
        seed(key, latest, "application/pdf");
        assertThat(storage.doc(key).readAllBytes()).isEqualTo(latest);
    }

    @Test
    void nonexistent_bucket_or_wrong_credentials_throws_LuuTruS3Exception() {
        String key = "applications/off/auth-check.pdf";
        seed(key, "secure".getBytes(StandardCharsets.UTF_8), "application/pdf");

        LuuTruS3Service missingBucket = newService(cfg.secretKey(), "khong-ton-tai-" + System.nanoTime());
        assertThatThrownBy(() -> missingBucket.doc(key)).isInstanceOf(LuuTruS3Exception.class);

        LuuTruS3Service badCreds = newService("wrong-secret", cfg.bucket());
        assertThatThrownBy(() -> badCreds.doc(key)).isInstanceOf(LuuTruS3Exception.class);
    }

    @Test
    void unreachable_endpoint_throws_LuuTruS3Exception() {
        LuuTruS3Service unreachable = new LuuTruS3Service(new TthcProperties(null, null, new TthcProperties.Storage(
                "http://localhost:1", cfg.region(), cfg.accessKey(), cfg.secretKey(), cfg.bucket(), 1)));
        assertThatThrownBy(() -> unreachable.doc("applications/off/a.pdf")).isInstanceOf(LuuTruS3Exception.class);
    }
}
