package vn.tthc.citizen.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.aop.aspectj.annotation.AspectJProxyFactory;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import vn.tthc.citizen.config.LoggingAspect;

/** Đặt trong gói service để pointcut thật của LoggingAspect bắt được lớp mẫu bên dưới. */
@ExtendWith(OutputCaptureExtension.class)
class LoggingAspectTest {

    static class MauService {
        public String ok(String secret) {
            return "done";
        }

        public void boom(String secret) {
            throw new IllegalStateException("hỏng");
        }
    }

    private MauService taoProxy() {
        AspectJProxyFactory f = new AspectJProxyFactory(new MauService());
        f.setProxyTargetClass(true);
        f.addAspect(LoggingAspect.class);
        return f.getProxy();
    }

    @Test
    void traVeKetQuaBinhThuong() {
        assertThat(taoProxy().ok("x")).isEqualTo("done");
    }

    @Test
    void ghiLogLoiKhongLoThamSoVaNemLaiLoi(CapturedOutput out) {
        assertThatThrownBy(() -> taoProxy().boom("so-cccd-001")).isInstanceOf(IllegalStateException.class);
        assertThat(out.getAll()).contains("boom failed", "IllegalStateException: hỏng").doesNotContain("so-cccd-001");
    }
}
