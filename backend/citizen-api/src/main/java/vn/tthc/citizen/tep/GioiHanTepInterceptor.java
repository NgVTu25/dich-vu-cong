/* Giới hạn số tệp xử lý cùng lúc (F-CM-006): mỗi tệp nằm trọn trong bộ nhớ, quá nhiều tệp thì API hết bộ nhớ. */
package vn.tthc.citizen.tep;

import vn.tthc.citizen.common.ApiException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import vn.tthc.citizen.config.TthcProperties;

@Component
public class GioiHanTepInterceptor implements HandlerInterceptor, WebMvcConfigurer {

    private static final Logger log = LoggerFactory.getLogger(GioiHanTepInterceptor.class);
    private final Semaphore luotXuLy;

    public GioiHanTepInterceptor(TthcProperties props) {
        this.luotXuLy = new Semaphore(props.storage().maxConcurrentFiles(), true);
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(this).addPathPatterns("/api/ho-so/*/tep", "/api/ho-so/*/tep/*",
                "/api/ho-so/*/nop", "/api/ho-so/*/nop-bo-sung");
    }

    /** Chờ một lát thay vì báo bận ngay, vì trang chi tiết hồ sơ tải mọi ảnh đính kèm cùng lúc. */
    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws InterruptedException {
        if (laXoaTep(request) || luotXuLy.tryAcquire(3, TimeUnit.SECONDS)) return true;
        log.warn("document.busy");
        throw ApiException.tao(HttpStatus.SERVICE_UNAVAILABLE, "MSG-E999");
    }

    /** Chạy sau khi gửi xong phản hồi, nên tệp tải về cũng được tính tới lúc rời bộ nhớ. */
    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        if (!laXoaTep(request)) luotXuLy.release();
    }

    /** Xóa tệp không nạp nội dung vào bộ nhớ nên không cần lượt. */
    private static boolean laXoaTep(HttpServletRequest request) { return "DELETE".equals(request.getMethod()); }
}
