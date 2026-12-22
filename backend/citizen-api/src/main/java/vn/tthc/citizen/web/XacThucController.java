/* API đăng nhập và lấy thông tin tài khoản công dân. */
package vn.tthc.citizen.web;

import java.util.Set;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.tthc.citizen.domain.VaiTro;
import vn.tthc.citizen.security.NguoiDungInfo;
import vn.tthc.citizen.security.XacThucService;

@RestController
@RequestMapping("/api/auth")
public class XacThucController {

    private final XacThucService authService;

    public XacThucController(XacThucService authService) { this.authService = authService; }

    @PostMapping("/login")
    public LoginResponse login(@RequestBody LoginRequest req) {
        XacThucService.LoginResult r = authService.login(req.username(), req.password(), Set.of(VaiTro.CITIZEN));
        return new LoginResponse(r.token().value(), r.token().expiresAt().toString(), r.user());
    }

    @GetMapping("/me")
    public NguoiDungInfo me() { return authService.me(); }

    public record LoginRequest(String username, String password) {}
    public record LoginResponse(String accessToken, String expiresAt, NguoiDungInfo user) {}
}
