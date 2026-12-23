/* API đăng ký, đăng nhập và lấy thông tin tài khoản công dân. */
package vn.tthc.citizen.web;

import java.util.Locale;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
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

    private final XacThucService xacThucService;

    public XacThucController(XacThucService xacThucService) { this.xacThucService = xacThucService; }

    @PostMapping("/login")
    public LoginResponse dangNhap(@RequestBody LoginRequest req) {
        XacThucService.LoginResult r = xacThucService.dangNhap(req.username(), req.password(), Set.of(VaiTro.CITIZEN));
        return new LoginResponse(r.token().value(), r.token().expiresAt().toString(), r.user());
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public NguoiDungInfo dangKy(@RequestBody RegisterRequest req) {
        return xacThucService.dangKy(req);
    }

    @GetMapping("/me")
    public NguoiDungInfo layThongTinCaNhan() { return xacThucService.layThongTinCaNhan(); }

    public record LoginRequest(String username, String password) {}
    public record LoginResponse(String accessToken, String expiresAt, NguoiDungInfo user) {}

    public record RegisterRequest(String fullName, String citizenId, String phone, String email, String password,
                                  Integer provinceCode, String provinceName, Integer wardCode, String wardName,
                                  String addressDetail) {
        public RegisterRequest {
            fullName = catKhoangTrang(fullName);
            citizenId = catKhoangTrang(citizenId);
            phone = catKhoangTrang(phone);
            email = email == null ? null : email.trim().toLowerCase(Locale.ROOT);
            provinceName = catKhoangTrang(provinceName);
            wardName = catKhoangTrang(wardName);
            addressDetail = catKhoangTrang(addressDetail);
        }
        private static String catKhoangTrang(String s) { return s == null ? null : s.trim(); }
    }
}
