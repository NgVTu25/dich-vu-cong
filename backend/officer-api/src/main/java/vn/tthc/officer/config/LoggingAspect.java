/* Đo thời gian chạy của mọi service/controller ở một chỗ, thay vì rải log trong từng lớp. */
package vn.tthc.officer.config;

import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Aspect
@Component
public class LoggingAspect {

    // Chỉ ghi DEBUG: mức log của lỗi (400 DEBUG, 409 INFO, 5xx ERROR) do ApiExceptionHandler quyết định theo DD.
    // Không ghi tham số, kết quả hay e.getMessage(): có thể chứa CCCD đầy đủ (vd. lỗi trùng unique của PostgreSQL).
    @Around("within(@org.springframework.stereotype.Service *) || within(@org.springframework.web.bind.annotation.RestController *)")
    public Object ghiLog(ProceedingJoinPoint pjp) throws Throwable {
        Logger log = LoggerFactory.getLogger(pjp.getSignature().getDeclaringType());
        long start = System.nanoTime();
        try {
            Object result = pjp.proceed();
            log.debug("call.ok method={} tookMs={}", pjp.getSignature().toShortString(), (System.nanoTime() - start) / 1_000_000);
            return result;
        } catch (Throwable e) {
            log.debug("call.failed method={} tookMs={} error={}", pjp.getSignature().toShortString(),
                    (System.nanoTime() - start) / 1_000_000, e.getClass().getSimpleName());
            throw e;
        }
    }
}
