/* Đăng nhập và quản lý thông tin cá nhân cho cán bộ (API-OFF-012, API-OFF-013). */
package vn.tthc.officer.web;

import java.util.Locale;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.tthc.officer.domain.VaiTro;
import vn.tthc.officer.security.NguoiDungInfo;
import vn.tthc.officer.security.XacThucService;

@RestController
@RequestMapping("/api/auth")
public class XacThucController {

    private final XacThucService authService;

    public XacThucController(XacThucService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    public LoginResponse login(@RequestBody LoginRequest req) {
        XacThucService.LoginResult result =
                authService.login(req.username(), req.password(), Set.of(VaiTro.OFFICER, VaiTro.ADMIN));
        return new LoginResponse(result.token().value(), result.token().expiresAt().toString(), result.user());
    }

    @GetMapping("/me")
    public NguoiDungInfo me() {
        return authService.me();
    }

    @PutMapping("/me")
    public NguoiDungInfo updateProfile(@RequestBody(required = false) UpdateProfileRequest req) {
        return authService.updateProfile(req);
    }

    @PutMapping("/me/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(@RequestBody(required = false) ChangePasswordRequest req) {
        authService.changePassword(req);
    }

    public record LoginRequest(String username, String password) {}

    public record LoginResponse(String accessToken, String expiresAt, NguoiDungInfo user) {}

    public record UpdateProfileRequest(String email, String phone) {
        public UpdateProfileRequest {
            email = email == null ? null : email.trim().toLowerCase(Locale.ROOT);
            phone = phone == null ? null : phone.trim();
        }
    }

    public record ChangePasswordRequest(String currentPassword, String newPassword) {}
}
