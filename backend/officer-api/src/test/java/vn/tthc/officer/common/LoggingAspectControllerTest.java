package vn.tthc.officer.common;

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
import org.springframework.web.bind.annotation.RestController;
import vn.tthc.officer.config.LoggingAspect;

/** Nằm ngoài gói service: chỉ nhánh @RestController của pointcut được bắt. */
@ExtendWith(OutputCaptureExtension.class)
class LoggingAspectControllerTest {

    private static final Logger GOC = (Logger) LoggerFactory.getLogger("vn.tthc");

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

    @BeforeEach
    void batDebug() {
        GOC.setLevel(Level.DEBUG);
    }

    @AfterEach
    void traLaiMucLog() {
        GOC.setLevel(null);
    }

    @SuppressWarnings("unchecked")
    private static <T> T taoProxy(T target) {
        AspectJProxyFactory f = new AspectJProxyFactory(target);
        f.setProxyTargetClass(true);
        f.addAspect(LoggingAspect.class);
        return (T) f.getProxy();
    }

    @Test
    void UT_152_controllerThrows_logsCallFailed(CapturedOutput out) {
        assertThatThrownBy(() -> taoProxy(new MauController()).boom()).isInstanceOf(IllegalStateException.class);
        assertThat(out.getAll()).contains("call.failed method=MauController.boom()", "error=IllegalStateException");
    }

    @Test
    void UT_153_plainClass_notLogged(CapturedOutput out) {
        assertThatThrownBy(() -> taoProxy(new LopThuong()).boom()).isInstanceOf(IllegalStateException.class);
        assertThat(out.getAll()).doesNotContain("call.failed");
    }
}
