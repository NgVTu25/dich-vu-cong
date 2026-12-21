/* Ghi log thời gian chạy và lỗi của mọi service/controller ở một chỗ, thay vì rải log trong từng lớp. */
package vn.tthc.citizen.config;

import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Aspect
@Component
public class LoggingAspect {

    // Chỉ log tên hàm, không log tham số/kết quả: chúng có thể chứa dữ liệu công dân hoặc nội dung tệp.
    @Around("within(vn.tthc.citizen.service..*) || within(@org.springframework.web.bind.annotation.RestController *)")
    public Object ghiLog(ProceedingJoinPoint pjp) throws Throwable {
        Logger log = LoggerFactory.getLogger(pjp.getSignature().getDeclaringType());
        String method = pjp.getSignature().getName();
        long start = System.nanoTime();
        try {
            Object result = pjp.proceed();
            log.debug("{} THANH CONG thoi gian chay Ms={}", method, (System.nanoTime() - start) / 1_000_000);
            return result;
        } catch (Throwable e) {
            log.warn("{} LOI thoi gian chay Ms={} error={}: {}", method, (System.nanoTime() - start) / 1_000_000,
                    e.getClass().getSimpleName(), e.getMessage());
            throw e;
        }
    }
}
