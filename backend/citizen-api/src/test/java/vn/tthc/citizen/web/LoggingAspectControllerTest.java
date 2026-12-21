package vn.tthc.citizen.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.aop.aspectj.annotation.AspectJProxyFactory;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.web.bind.annotation.RestController;
import vn.tthc.citizen.config.LoggingAspect;

/** Nằm ngoài gói service: chỉ nhánh @RestController của pointcut được bắt. */
@ExtendWith(OutputCaptureExtension.class)
class LoggingAspectControllerTest {

    @RestController
    static class MauController {
        public void boom() {
            throw new IllegalStateException("controller hỏng");
        }
    }

    static class LopThuong {
        public void boom() {
            throw new IllegalStateException("lớp thường hỏng");
        }
    }

    @SuppressWarnings("unchecked")
    private static <T> T taoProxy(T target) {
        AspectJProxyFactory f = new AspectJProxyFactory(target);
        f.setProxyTargetClass(true);
        f.addAspect(LoggingAspect.class);
        return (T) f.getProxy();
    }

    @Test
    void ghiLogLoiCuaController(CapturedOutput out) {
        assertThatThrownBy(() -> taoProxy(new MauController()).boom()).isInstanceOf(IllegalStateException.class);
        assertThat(out.getAll()).contains("boom failed", "controller hỏng");
    }

    @Test
    void khongBatLopNgoaiServiceVaController(CapturedOutput out) {
        assertThatThrownBy(() -> taoProxy(new LopThuong()).boom()).isInstanceOf(IllegalStateException.class);
        assertThat(out.getAll()).doesNotContain("boom failed");
    }
}
