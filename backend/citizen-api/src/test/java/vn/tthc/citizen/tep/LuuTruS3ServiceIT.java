/* Kiểm thử LuuTruS3Service (citizen-api) với SeaweedFS thật trong Docker. */
package vn.tthc.citizen.tep;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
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
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.utility.MountableFile;
import vn.tthc.citizen.common.LuuTruS3Exception;
import vn.tthc.citizen.config.AppConfig;
import vn.tthc.citizen.config.TthcProperties;

@SpringJUnitConfig(classes = AppConfig.class, initializers = ConfigDataApplicationContextInitializer.class)
@ActiveProfiles("test")
class LuuTruS3ServiceIT {

    static GenericContainer<?> seaweed;
    static TthcProperties.Storage cfg;
    static String endpoint;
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
        storage = newService(endpoint, cfg.secretKey());
        waitReady();
    }

    @AfterAll
    static void stop() {
        if (seaweed != null) {
            seaweed.stop();
        }
    }

    private static LuuTruS3Service newService(String targetEndpoint, String secretKey) {
        return new LuuTruS3Service(new TthcProperties(null, null, new TthcProperties.Storage(
                targetEndpoint, cfg.region(), cfg.accessKey(), secretKey, cfg.bucket(), 1, 1)));
    }

    private static void waitReady() throws Exception {
        LuuTruS3Exception last = null;
        for (int i = 0; i < 20; i++) {
            try {
                storage.damBaoBucketTonTai();
                return;
            } catch (LuuTruS3Exception e) {
                last = e;
                Thread.sleep(1000);
            }
        }
        throw last != null ? last : new IllegalStateException("SeaweedFS S3 chưa sẵn sàng");
    }

    @Test
    void UT_234_listOldKeys_onlyDocumentsWrittenBeforeCutoff() {
        storage.ghi("applications/a/b.pdf", new byte[] {1}, "application/pdf");
        storage.ghi("khac/c.pdf", new byte[] {1}, "application/pdf");

        assertThat(storage.layKhoaGhiTruoc(Instant.now().plusSeconds(3600)))
                .contains("applications/a/b.pdf").doesNotContain("khac/c.pdf");
        assertThat(storage.layKhoaGhiTruoc(Instant.now().minusSeconds(3600))).isEmpty();
    }

    @Test
    void UT_059_put_get_delete_with_auto_created_bucket() throws java.io.IOException {
        byte[] content = "%PDF-1.4 noi dung mau".getBytes(StandardCharsets.UTF_8);
        String key = "applications/x/y.pdf";

        storage.ghi(key, content, "application/pdf");
        assertThat(storage.doc(key).readAllBytes()).isEqualTo(content);
        storage.xoa(key);
        assertThatThrownBy(() -> storage.doc(key)).isInstanceOf(LuuTruS3Exception.class);
        storage.xoa(key);
    }

    @Test
    void overwrite_existing_key_returns_latest_content() throws java.io.IOException {
        String key = "applications/overwrite/file.pdf";
        byte[] first = "ban dau".getBytes(StandardCharsets.UTF_8);
        byte[] second = "ban cap nhat moi nhat".getBytes(StandardCharsets.UTF_8);

        storage.ghi(key, first, "application/pdf");
        storage.ghi(key, second, "application/pdf");
        assertThat(storage.doc(key).readAllBytes()).isEqualTo(second);
        storage.xoa(key);
    }

    @Test
    void put_and_get_empty_file_zero_bytes() throws java.io.IOException {
        String key = "applications/empty/zero.bin";
        storage.ghi(key, new byte[0], "application/octet-stream");
        assertThat(storage.doc(key).readAllBytes()).isEmpty();
        storage.xoa(key);
    }

    @Test
    void put_and_get_nested_key_with_spaces_and_unicode() throws java.io.IOException {
        String key = "applications/2026/hồ-sơ-01/to khai dinh kem.pdf";
        byte[] content = "noi dung tieng viet".getBytes(StandardCharsets.UTF_8);

        storage.ghi(key, content, "application/pdf");
        assertThat(storage.doc(key).readAllBytes()).isEqualTo(content);
        storage.xoa(key);
        assertThatThrownBy(() -> storage.doc(key)).isInstanceOf(LuuTruS3Exception.class);
    }

    @Test
    void damBaoBucketTonTai_is_idempotent_and_thread_safe() throws Exception {
        LuuTruS3Service fresh = newService(endpoint, cfg.secretKey());
        int threads = 4;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch startGate = new CountDownLatch(1);
        List<Future<?>> futures = new ArrayList<>();
        try {
            for (int i = 0; i < threads; i++) {
                futures.add(pool.submit(() -> {
                    startGate.await();
                    fresh.damBaoBucketTonTai();
                    fresh.damBaoBucketTonTai();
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
        LuuTruS3Service badCreds = newService(endpoint, "wrong-secret");
        byte[] payload = "data".getBytes(StandardCharsets.UTF_8);

        assertThatThrownBy(() -> badCreds.ghi("applications/err/a.pdf", payload, "application/pdf"))
                .isInstanceOf(LuuTruS3Exception.class);
        assertThatThrownBy(() -> badCreds.doc("applications/err/a.pdf"))
                .isInstanceOf(LuuTruS3Exception.class);
        assertThatThrownBy(() -> badCreds.xoa("applications/err/a.pdf"))
                .isInstanceOf(LuuTruS3Exception.class);

        LuuTruS3Service unreachable = newService("http://localhost:1", cfg.secretKey());
        assertThatThrownBy(() -> unreachable.ghi("applications/err/a.pdf", payload, "application/pdf"))
                .isInstanceOf(LuuTruS3Exception.class);
        assertThatThrownBy(() -> unreachable.doc("applications/err/a.pdf"))
                .isInstanceOf(LuuTruS3Exception.class);
        assertThatThrownBy(() -> unreachable.xoa("applications/err/a.pdf"))
                .isInstanceOf(LuuTruS3Exception.class);
    }
}
