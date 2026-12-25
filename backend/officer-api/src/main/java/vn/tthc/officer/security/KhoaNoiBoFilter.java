/** Request không có access token hợp lệ phải có khóa nội bộ của máy chủ web, nên bên khác không gọi thẳng được. */
package vn.tthc.officer.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.http.MediaType;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;
import vn.tthc.officer.config.TthcProperties;

public class KhoaNoiBoFilter extends OncePerRequestFilter {

    public static final String HEADER = "X-Internal-Key";

    private final byte[] khoaNoiBo;

    public KhoaNoiBoFilter(TthcProperties props) {
        khoaNoiBo = props.security().internalKey().getBytes(StandardCharsets.UTF_8);
        if (khoaNoiBo.length < 32) {
            throw new IllegalStateException("tthc.security.internal-key phải dài ít nhất 32 byte");
        }
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest req) {
        return "/actuator/health".equals(req.getRequestURI());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        boolean daDangNhap = SecurityContextHolder.getContext().getAuthentication() != null;
        String khoaNhan = req.getHeader(HEADER);
        if (daDangNhap || khoaNhan != null && MessageDigest.isEqual(khoaNoiBo, khoaNhan.getBytes(StandardCharsets.UTF_8))) {
            chain.doFilter(req, res);
            return;
        }
        // 403, không phải 401: máy chủ web hiểu 401 là hết phiên và sẽ đăng xuất người dùng.
        res.setStatus(HttpServletResponse.SC_FORBIDDEN);
        res.setContentType(MediaType.APPLICATION_JSON_VALUE);
        res.setCharacterEncoding(StandardCharsets.UTF_8.name());
        res.getWriter().write("{\"message\":\"Cần đăng nhập hoặc gọi qua máy chủ web.\"}");
    }
}
