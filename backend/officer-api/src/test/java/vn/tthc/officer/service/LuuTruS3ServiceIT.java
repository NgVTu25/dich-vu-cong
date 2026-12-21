/* Kiểm thử LuuTruS3Service (officer-api) với SeaweedFS thật trong Docker. */
package vn.tthc.officer.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.URI;
import java.nio.file.Path;
import java.time.Duration;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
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
import vn.tthc.officer.config.TthcProperties;

class LuuTruS3ServiceIT {

    static GenericContainer<?> seaweed;
    static S3Client seedClient;
    static String bucket;
    static LuuTruS3Service storage;

    @BeforeAll
    static void start() {
        seaweed = new GenericContainer<>("chrislusf/seaweedfs:latest")
                .withCopyFileToContainer(MountableFile.forHostPath(Path.of("../../infra/s3.json")), "/etc/seaweedfs/s3.json")
                .withCommand("server", "-s3", "-s3.config=/etc/seaweedfs/s3.json", "-s3.port=8333")
                .withExposedPorts(8333)
                .waitingFor(Wait.forListeningPorts(8333).withStartupTimeout(Duration.ofMinutes(2)));
        seaweed.start();
        String endpoint = "http://" + seaweed.getHost() + ":" + seaweed.getMappedPort(8333);
        bucket = "test-officer-bucket-" + System.nanoTime();
        seedClient = S3Client.builder()
                .endpointOverride(URI.create(endpoint))
                .region(Region.of("us-east-1"))
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create("tthc-access", "tthc-secret-local-only")))
                .forcePathStyle(true)
                .requestChecksumCalculation(RequestChecksumCalculation.WHEN_REQUIRED)
                .responseChecksumValidation(ResponseChecksumValidation.WHEN_REQUIRED)
                .build();
        storage = new LuuTruS3Service(new TthcProperties(new TthcProperties.Storage(
                endpoint, "us-east-1", "tthc-access", "tthc-secret-local-only", bucket)));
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

    @Test
    void get_existing_object_and_throw_when_missing() throws Exception {
        byte[] content = "%PDF-1.4 du lieu can bo doc".getBytes();
        String key = "applications/off/sample.pdf";
        RuntimeException last = null;
        for (int i = 0; i < 20; i++) {
            try {
                seedClient.createBucket(b -> b.bucket(bucket));
                seedClient.putObject(b -> b.bucket(bucket).key(key).contentType("application/pdf"),
                        RequestBody.fromBytes(content));
                last = null;
                break;
            } catch (RuntimeException e) {
                last = e;
                Thread.sleep(1000);
            }
        }
        assertThat(last).isNull();

        assertThat(storage.get(key)).isEqualTo(content);
        assertThatThrownBy(() -> storage.get("khong-ton-tai.pdf")).isInstanceOf(LuuTruS3Exception.class);
    }
}
