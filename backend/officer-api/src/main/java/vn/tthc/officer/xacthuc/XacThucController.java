/** API đăng nhập và lấy thông tin tài khoản cán bộ/quản trị viên. */
package vn.tthc.officer.xacthuc;

import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.tthc.officer.nhatky.DongNhatKy;
import vn.tthc.officer.nhatky.ThaoTac;
import vn.tthc.officer.taikhoan.VaiTro;
import vn.tthc.officer.nhatky.NhatKyThaoTacService;

@RestController
@RequestMapping("/api/xac-thuc")
public class XacThucController {

    private static final Set<VaiTro> VAI_TRO_CHO_PHEP = Set.of(VaiTro.OFFICER, VaiTro.ADMIN);

    private final XacThucService xacThucService;

    private final NhatKyThaoTacService nhatKy;

    public XacThucController(XacThucService xacThucService, NhatKyThaoTacService nhatKy) {
        this.xacThucService = xacThucService;
        this.nhatKy = nhatKy;
    }

    @PostMapping("/dang-nhap")
    public KetQuaDangNhap dangNhap(@RequestBody YeuCauDangNhap yeuCau) {
        var phien = xacThucService.dangNhap(yeuCau.tenDangNhap(), yeuCau.matKhau(), VAI_TRO_CHO_PHEP);
        // Ghi ở đây để chỉ ghi khi giao dịch đăng nhập đã commit (F-CM-007 bước 1.4).
        var id = phien.nguoiDung().id();
        nhatKy.ghiSau(DongNhatKy.veTaiKhoan(ThaoTac.LOGIN_SUCCESS, id, id, null));
        return taoKetQua(phien);
    }

    @PostMapping("/lam-moi")
    public KetQuaDangNhap lamMoi(@RequestBody YeuCauTokenLamMoi yeuCau) {
        return taoKetQua(xacThucService.lamMoi(yeuCau.tokenLamMoi(), VAI_TRO_CHO_PHEP));
    }

    @PostMapping("/dang-xuat")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void dangXuat(@RequestBody YeuCauTokenLamMoi yeuCau) { xacThucService.dangXuat(yeuCau.tokenLamMoi()); }

    @GetMapping("/toi")
    public ThongTinNguoiDung layThongTinCaNhan() { return xacThucService.layThongTinCaNhan(); }

    @PutMapping("/toi")
    public ThongTinNguoiDung suaThongTin(@RequestBody YeuCauSuaThongTin yeuCau) {
        return xacThucService.suaThongTin(yeuCau.email(), yeuCau.soDienThoai());
    }

    @PutMapping("/toi/mat-khau")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void doiMatKhau(@RequestBody YeuCauDoiMatKhau yeuCau) {
        xacThucService.doiMatKhau(yeuCau.matKhauHienTai(), yeuCau.matKhauMoi());
    }

    private static KetQuaDangNhap taoKetQua(XacThucService.PhienDangNhap phien) {
        var tokenLamMoi = phien.tokenLamMoi();
        return new KetQuaDangNhap(phien.token().value(), phien.token().expiresAt().toString(),
                tokenLamMoi == null ? null : tokenLamMoi.value(),
                tokenLamMoi == null ? null : tokenLamMoi.expiresAt().toString(), phien.nguoiDung());
    }

    public record YeuCauDangNhap(String tenDangNhap, String matKhau) {}
    public record YeuCauTokenLamMoi(String tokenLamMoi) {}
    public record YeuCauSuaThongTin(String email, String soDienThoai) {}
    public record YeuCauDoiMatKhau(String matKhauHienTai, String matKhauMoi) {}
    public record KetQuaDangNhap(String token, String hetHanLuc, String tokenLamMoi, String tokenLamMoiHetHanLuc,
                                 ThongTinNguoiDung nguoiDung) {}
}
