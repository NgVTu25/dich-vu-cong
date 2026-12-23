/** API đăng nhập và lấy thông tin tài khoản cán bộ/quản trị viên. */
package vn.tthc.officer.web;

import java.util.Set;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.tthc.officer.domain.VaiTro;
import vn.tthc.officer.security.ThongTinNguoiDung;
import vn.tthc.officer.security.XacThucService;

@RestController
@RequestMapping("/api/xac-thuc")
public class XacThucController {

    private final XacThucService xacThucService;

    public XacThucController(XacThucService xacThucService) { this.xacThucService = xacThucService; }

    @PostMapping("/dang-nhap")
    public KetQuaDangNhap dangNhap(@RequestBody YeuCauDangNhap yeuCau) {
        XacThucService.PhienDangNhap phien =
                xacThucService.dangNhap(yeuCau.tenDangNhap(), yeuCau.matKhau(), Set.of(VaiTro.OFFICER, VaiTro.ADMIN));
        return new KetQuaDangNhap(phien.token().value(), phien.token().expiresAt().toString(), phien.nguoiDung());
    }

    @GetMapping("/toi")
    public ThongTinNguoiDung layThongTinCaNhan() { return xacThucService.layThongTinCaNhan(); }

    public record YeuCauDangNhap(String tenDangNhap, String matKhau) {}
    public record KetQuaDangNhap(String token, String hetHanLuc, ThongTinNguoiDung nguoiDung) {}
}
