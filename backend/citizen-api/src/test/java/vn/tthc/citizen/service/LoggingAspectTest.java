package vn.tthc.citizen.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.slf4j.LoggerFactory;
import org.springframework.aop.aspectj.annotation.AspectJProxyFactory;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import vn.tthc.citizen.config.LoggingAspect;

/** Đặt trong gói service để pointcut thật của LoggingAspect bắt được lớp mẫu bên dưới. */
@ExtendWith(OutputCaptureExtension.class)
class LoggingAspectTest {

    private static final Logger GOC = (Logger) LoggerFactory.getLogger("vn.tthc");

    static class MauService {
        public String ok(String secret) {
            return "done";
        }

        public void boom(String secret) {
            // Giống lỗi trùng unique của PostgreSQL: thông điệp chứa nguyên giá trị.
            throw new IllegalStateException("Key (so_cccd)=(" + secret + ") already exists");
        }
    }

    @BeforeEach
    void batDebug() {
        GOC.setLevel(Level.DEBUG);
    }

    @AfterEach
    void traLaiMucLog() {
        GOC.setLevel(null);
    }

    private MauService taoProxy() {
        AspectJProxyFactory f = new AspectJProxyFactory(new MauService());
        f.setProxyTargetClass(true);
        f.addAspect(LoggingAspect.class);
        return f.getProxy();
    }

    @Test
    void UT_150_serviceOk_returnsResultAndLogsCallOk(CapturedOutput out) {
        assertThat(taoProxy().ok("001099012345")).isEqualTo("done");
        assertThat(out.getAll()).contains("call.ok method=MauService.ok(..) tookMs=").doesNotContain("001099012345");
    }

    @Test
    void UT_151_serviceThrows_rethrowsAndLogsCallFailedWithoutCccd(CapturedOutput out) {
        assertThatThrownBy(() -> taoProxy().boom("001099012345")).isInstanceOf(IllegalStateException.class);
        assertThat(out.getAll())
                .contains("call.failed method=MauService.boom(..)", "error=IllegalStateException")
                .doesNotContain("001099012345")
                .doesNotContain("WARN");
    }
}
