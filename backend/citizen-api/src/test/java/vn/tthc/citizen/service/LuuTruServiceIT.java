/* DD-API-CIT-004 › LuuTruService – kiểm thử với SeaweedFS thật trong Docker (UT-059). */
package vn.tthc.citizen.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Path;
import java.time.Duration;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.utility.MountableFile;
import vn.tthc.citizen.config.TthcProperties;

class LuuTruServiceIT {

    static GenericContainer<?> seaweed;
    static LuuTruService storage;

    @BeforeAll
    static void start() {
        seaweed = new GenericContainer<>("chrislusf/seaweedfs:latest")
                .withCopyFileToContainer(MountableFile.forHostPath(Path.of("../../infra/s3.json")), "/etc/seaweedfs/s3.json")
                .withCommand("server", "-s3", "-s3.config=/etc/seaweedfs/s3.json", "-s3.port=8333")
                .withExposedPorts(8333)
                .waitingFor(Wait.forListeningPorts(8333).withStartupTimeout(Duration.ofMinutes(2)));
        seaweed.start();
        String endpoint = "http://" + seaweed.getHost() + ":" + seaweed.getMappedPort(8333);
        TthcProperties props = new TthcProperties(null, null, null, new TthcProperties.Storage(
                endpoint, "us-east-1", "tthc-access", "tthc-secret-local-only", "test-bucket-" + System.nanoTime()));
        storage = new LuuTruService(props);
    }

    @AfterAll
    static void stop() {
        if (seaweed != null) {
            seaweed.stop();
        }
    }

    @Test
    void UT_059_put_get_delete_with_auto_created_bucket() throws Exception {
        byte[] content = "%PDF-1.4 noi dung mau".getBytes();
        String key = "applications/x/y.pdf";

        LuuTruException last = null;
        for (int i = 0; i < 20; i++) {
            try {
                storage.put(key, content, "application/pdf");
                last = null;
                break;
            } catch (LuuTruException e) {
                last = e;
                Thread.sleep(1000);
            }
        }
        assertThat(last).isNull();

        assertThat(storage.get(key)).isEqualTo(content);
        storage.delete(key);
        assertThatThrownBy(() -> storage.get(key)).isInstanceOf(LuuTruException.class);
        storage.delete(key);
    }
}
