/*
 * Giới hạn số tệp xử lý cùng lúc (F-CM-006): mỗi tệp nằm trọn trong bộ nhớ, quá nhiều tệp thì API hết bộ nhớ.
 * Giới hạn số lượt tải lên của mỗi người (QA-15), để một tài khoản không chiếm hết lượt xử lý.
 */
package vn.tthc.citizen.tep;

import vn.tthc.citizen.common.ApiException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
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
import vn.tthc.citizen.xacthuc.CurrentUser;

@Component
public class GioiHanTepInterceptor implements HandlerInterceptor, WebMvcConfigurer {

    private static final Logger log = LoggerFactory.getLogger(GioiHanTepInterceptor.class);
    private static final Duration KHUNG_THOI_GIAN = Duration.ofMinutes(10);
    private final Semaphore luotXuLy;
    private final int soLuotTaiToiDa;
    private final Clock clock;
    // shortcut: đếm trong bộ nhớ từng instance, khởi động lại thì đếm lại; chạy nhiều instance thì chuyển sang kho chung.
    private final Map<UUID, Deque<Instant>> luotTaiLen = new ConcurrentHashMap<>();

    public GioiHanTepInterceptor(TthcProperties props, Clock clock) {
        this.luotXuLy = new Semaphore(props.storage().maxConcurrentFiles(), true);
        this.soLuotTaiToiDa = props.storage().maxUploadsPerUser();
        if (soLuotTaiToiDa < 1) throw new IllegalStateException("tthc.storage.max-uploads-per-user phải từ 1 trở lên");
        this.clock = clock;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(this).addPathPatterns("/api/ho-so/*/tep", "/api/ho-so/*/tep/*");
    }

    /** Chờ một lát thay vì báo bận ngay, vì trang chi tiết hồ sơ tải mọi ảnh đính kèm cùng lúc. */
    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws InterruptedException {
        if ("POST".equals(request.getMethod())) tinhLuotTaiLen(CurrentUser.layMaNguoiDung());
        if (laXoaTep(request) || luotXuLy.tryAcquire(3, TimeUnit.SECONDS)) return true;
        log.warn("document.busy");
        throw ApiException.tao(HttpStatus.SERVICE_UNAVAILABLE, "MSG-E999");
    }

    /** Tính cả lần tải bị từ chối vì tệp sai, vì máy chủ vẫn phải nhận và kiểm tra tệp đó. */
    private void tinhLuotTaiLen(UUID idNguoiDung) {
        Instant hienTai = clock.instant();
        Deque<Instant> cacLuot = luotTaiLen.computeIfAbsent(idNguoiDung, id -> new ArrayDeque<>());
        synchronized (cacLuot) {
            while (!cacLuot.isEmpty() && !cacLuot.peekFirst().isAfter(hienTai.minus(KHUNG_THOI_GIAN))) cacLuot.pollFirst();
            if (cacLuot.size() < soLuotTaiToiDa) {
                cacLuot.addLast(hienTai);
                return;
            }
        }
        log.warn("document.rate.limited userId={}", idNguoiDung);
        throw ApiException.tao(HttpStatus.TOO_MANY_REQUESTS, "MSG-E050", KHUNG_THOI_GIAN.toMinutes());
    }

    /** Chạy sau khi gửi xong phản hồi, nên tệp tải về cũng được tính tới lúc rời bộ nhớ. */
    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        if (!laXoaTep(request)) luotXuLy.release();
    }

    /** Xóa tệp không nạp nội dung vào bộ nhớ nên không cần lượt. */
    private static boolean laXoaTep(HttpServletRequest request) { return "DELETE".equals(request.getMethod()); }
}
