/* Kiểm thử LuuTruS3Service (citizen-api) với SeaweedFS thật trong Docker. */
package vn.tthc.citizen.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.utility.MountableFile;
import vn.tthc.citizen.config.AppConfig;
import vn.tthc.citizen.config.TthcProperties;

// Chỉ nạp cấu hình (application.yml + application-test.yml), không khởi động cả ứng dụng.
@SpringJUnitConfig(classes = AppConfig.class, initializers = ConfigDataApplicationContextInitializer.class)
@ActiveProfiles("test")
class LuuTruS3ServiceIT {

    static GenericContainer<?> seaweed;
    static TthcProperties.Storage cfg;
    static String endpoint;
    static String bucket;
    static LuuTruS3Service storage;

    @BeforeAll
    static void start(@Autowired TthcProperties props) throws Exception {
        cfg = props.storage();
        seaweed = new GenericContainer<>("chrislusf/seaweedfs:latest")
                .withCopyFileToContainer(MountableFile.forHostPath(Path.of("../../infra/s3.json")), "/etc/seaweedfs/s3.json")
                .withCommand("server", "-s3", "-s3.config=/etc/seaweedfs/s3.json", "-s3.port=8333")
                .withExposedPorts(8333)
                .waitingFor(Wait.forListeningPorts(8333).withStartupTimeout(Duration.ofMinutes(2)));
        seaweed.start();
        endpoint = "http://" + seaweed.getHost() + ":" + seaweed.getMappedPort(8333);
        bucket = "test-bucket-" + System.nanoTime();
        storage = newService(endpoint, cfg.secretKey(), bucket);
        waitReady();
    }

    @AfterAll
    static void stop() {
        if (seaweed != null) {
            seaweed.stop();
        }
    }

    private static LuuTruS3Service newService(String targetEndpoint, String secretKey, String targetBucket) {
        return new LuuTruS3Service(new TthcProperties(new TthcProperties.Storage(
                targetEndpoint, cfg.region(), cfg.accessKey(), secretKey, targetBucket)));
    }

    private static void waitReady() throws Exception {
        LuuTruS3Exception last = null;
        for (int i = 0; i < 20; i++) {
            try {
                storage.ensureBucket();
                return;
            } catch (LuuTruS3Exception e) {
                last = e;
                Thread.sleep(1000);
            }
        }
        throw last != null ? last : new IllegalStateException("SeaweedFS S3 chưa sẵn sàng");
    }

    @Test
    void UT_059_put_get_delete_with_auto_created_bucket() {
        byte[] content = "%PDF-1.4 noi dung mau".getBytes(StandardCharsets.UTF_8);
        String key = "applications/x/y.pdf";

        storage.put(key, content, "application/pdf");
        assertThat(storage.get(key)).isEqualTo(content);
        storage.delete(key);
        assertThatThrownBy(() -> storage.get(key)).isInstanceOf(LuuTruS3Exception.class);
        storage.delete(key);
    }

    @Test
    void overwrite_existing_key_returns_latest_content() {
        String key = "applications/overwrite/file.pdf";
        byte[] first = "ban dau".getBytes(StandardCharsets.UTF_8);
        byte[] second = "ban cap nhat moi nhat".getBytes(StandardCharsets.UTF_8);

        storage.put(key, first, "application/pdf");
        storage.put(key, second, "application/pdf");
        assertThat(storage.get(key)).isEqualTo(second);
        storage.delete(key);
    }

    @Test
    void put_and_get_empty_file_zero_bytes() {
        String key = "applications/empty/zero.bin";
        storage.put(key, new byte[0], "application/octet-stream");
        assertThat(storage.get(key)).isEmpty();
        storage.delete(key);
    }

    @Test
    void put_and_get_nested_key_with_spaces_and_unicode() {
        String key = "applications/2026/hồ-sơ-01/to khai dinh kem.pdf";
        byte[] content = "noi dung tieng viet".getBytes(StandardCharsets.UTF_8);

        storage.put(key, content, "application/pdf");
        assertThat(storage.get(key)).isEqualTo(content);
        storage.delete(key);
        assertThatThrownBy(() -> storage.get(key)).isInstanceOf(LuuTruS3Exception.class);
    }

    @Test
    void ensureBucket_is_idempotent_and_thread_safe() throws Exception {
        LuuTruS3Service fresh = newService(endpoint, cfg.secretKey(), bucket);
        int threads = 4;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch startGate = new CountDownLatch(1);
        List<Future<?>> futures = new ArrayList<>();
        try {
            for (int i = 0; i < threads; i++) {
                futures.add(pool.submit(() -> {
                    startGate.await();
                    fresh.ensureBucket();
                    fresh.ensureBucket();
                    return null;
                }));
            }
            startGate.countDown();
            for (Future<?> f : futures) {
                f.get(30, TimeUnit.SECONDS);
            }
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void wrong_credentials_or_unreachable_endpoint_throws_LuuTruS3Exception() {
        LuuTruS3Service badCreds = newService(endpoint, "wrong-secret", bucket);
        byte[] payload = "data".getBytes(StandardCharsets.UTF_8);

        assertThatThrownBy(() -> badCreds.put("applications/err/a.pdf", payload, "application/pdf"))
                .isInstanceOf(LuuTruS3Exception.class);
        assertThatThrownBy(() -> badCreds.get("applications/err/a.pdf"))
                .isInstanceOf(LuuTruS3Exception.class);
        assertThatThrownBy(() -> badCreds.delete("applications/err/a.pdf"))
                .isInstanceOf(LuuTruS3Exception.class);

        LuuTruS3Service unreachable = newService("http://localhost:1", cfg.secretKey(), bucket);
        assertThatThrownBy(() -> unreachable.put("applications/err/a.pdf", payload, "application/pdf"))
                .isInstanceOf(LuuTruS3Exception.class);
        assertThatThrownBy(() -> unreachable.get("applications/err/a.pdf"))
                .isInstanceOf(LuuTruS3Exception.class);
        assertThatThrownBy(() -> unreachable.delete("applications/err/a.pdf"))
                .isInstanceOf(LuuTruS3Exception.class);
    }
}
