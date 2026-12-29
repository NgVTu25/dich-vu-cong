/* Gán traceId vào MDC và header X-Trace-Id, ghi 1 dòng log cho mỗi request (DD_F-CM-003 bước 6-8). */
package vn.tthc.officer.common;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class TraceIdFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(TraceIdFilter.class);
    private static final String HEADER = "X-Trace-Id";
    private static final Pattern VALID = Pattern.compile("^[A-Za-z0-9-]{8,64}$");

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        String incoming = req.getHeader(HEADER);
        String traceId = incoming != null && VALID.matcher(incoming).matches() ? incoming : UUID.randomUUID().toString();
        MDC.put("traceId", traceId);
        res.setHeader(HEADER, traceId);
        long batDau = System.nanoTime();
        boolean xong = false;
        try {
            chain.doFilter(req, res);
            xong = true;
        } finally {
            // Đường dẫn chưa giải mã, không có query string: không lọt từ khóa tìm kiếm, không chèn được dòng log giả.
            if (!"/actuator/health".equals(req.getRequestURI())) {
                log.info("http.request method={} path={} status={} tookMs={}", req.getMethod(), req.getRequestURI(),
                        xong ? res.getStatus() : 500, (System.nanoTime() - batDau) / 1_000_000);
            }
            MDC.remove("traceId");
        }
    }
}
