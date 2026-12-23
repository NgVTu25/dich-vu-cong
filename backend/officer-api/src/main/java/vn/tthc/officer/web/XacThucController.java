/** API đăng nhập và lấy thông tin tài khoản cán bộ/quản trị viên. */
package vn.tthc.officer.web;

import java.util.Set;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.tthc.officer.domain.VaiTro;
import vn.tthc.officer.security.NguoiDungInfo;
import vn.tthc.officer.security.XacThucService;

@RestController
@RequestMapping("/api/auth")
public class XacThucController {

    private final XacThucService xacThucService;

    public XacThucController(XacThucService xacThucService) { this.xacThucService = xacThucService; }

    @PostMapping("/login")
    public LoginResponse dangNhap(@RequestBody LoginRequest req) {
        XacThucService.LoginResult r =
                xacThucService.dangNhap(req.username(), req.password(), Set.of(VaiTro.OFFICER, VaiTro.ADMIN));
        return new LoginResponse(r.token().value(), r.token().expiresAt().toString(), r.user());
    }

    @GetMapping("/me")
    public NguoiDungInfo layThongTinCaNhan() { return xacThucService.layThongTinCaNhan(); }

    public record LoginRequest(String username, String password) {}
    public record LoginResponse(String accessToken, String expiresAt, NguoiDungInfo user) {}
}
