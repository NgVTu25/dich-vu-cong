/* Đăng ký, đăng nhập cho người dân. */
package vn.tthc.citizen.web;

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
import vn.tthc.citizen.domain.VaiTro;
import vn.tthc.citizen.security.NguoiDungInfo;
import vn.tthc.citizen.security.XacThucService;

@RestController
@RequestMapping("/api/auth")
public class XacThucController {

    private final XacThucService authService;

    public XacThucController(XacThucService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    public LoginResponse login(@RequestBody LoginRequest req) {
        XacThucService.LoginResult result = authService.login(req.username(), req.password(), Set.of(VaiTro.CITIZEN));
        return new LoginResponse(result.token().value(), result.token().expiresAt().toString(), result.user());
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public NguoiDungInfo register(@RequestBody RegisterRequest req) {
        return authService.registerCitizen(req);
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

    public record RegisterRequest(String fullName, String citizenId, String phone, String email, String password,
                                  Integer provinceCode, String provinceName, Integer wardCode, String wardName,
                                  String addressDetail) {
        public RegisterRequest {
            fullName = trim(fullName);
            citizenId = trim(citizenId);
            phone = trim(phone);
            email = email == null ? null : email.trim().toLowerCase(Locale.ROOT);
            provinceName = trim(provinceName);
            wardName = trim(wardName);
            addressDetail = trim(addressDetail);
        }

        private static String trim(String s) {
            return s == null ? null : s.trim();
        }
    }

    public record UpdateProfileRequest(String email, String phone) {
        public UpdateProfileRequest {
            email = email == null ? null : email.trim().toLowerCase(Locale.ROOT);
            phone = phone == null ? null : phone.trim();
        }
    }

    public record ChangePasswordRequest(String currentPassword, String newPassword) {}
}
