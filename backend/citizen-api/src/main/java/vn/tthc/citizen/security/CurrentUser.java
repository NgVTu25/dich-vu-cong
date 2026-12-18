/* Tiện ích lấy thông tin người dùng hiện tại từ JWT đã được Spring Security kiểm tra. */
package vn.tthc.citizen.security;

import java.util.UUID;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

public final class CurrentUser {

    private CurrentUser() {
    }

    public static UUID id() {
        return UUID.fromString(token().getToken().getSubject());
    }

    public static String username() {
        return token().getToken().getClaimAsString(JwtService.CLAIM_USERNAME);
    }

    private static JwtAuthenticationToken token() {
        if (SecurityContextHolder.getContext().getAuthentication() instanceof JwtAuthenticationToken jwt) {
            return jwt;
        }
        throw new IllegalStateException("Chưa đăng nhập");
    }
}
