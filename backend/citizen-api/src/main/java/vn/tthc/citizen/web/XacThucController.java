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
import vn.tthc.citizen.security.ThongTinNguoiDung;
import vn.tthc.citizen.security.XacThucService;

@RestController
@RequestMapping("/api/xac-thuc")
public class XacThucController {

    private static final Set<VaiTro> VAI_TRO_CHO_PHEP = Set.of(VaiTro.CITIZEN);

    private final XacThucService xacThucService;

    public XacThucController(XacThucService xacThucService) { this.xacThucService = xacThucService; }

    @PostMapping("/dang-nhap")
    public KetQuaDangNhap dangNhap(@RequestBody YeuCauDangNhap yeuCau) {
        return taoKetQua(xacThucService.dangNhap(yeuCau.tenDangNhap(), yeuCau.matKhau(), VAI_TRO_CHO_PHEP));
    }

    @PostMapping("/lam-moi")
    public KetQuaDangNhap lamMoi(@RequestBody YeuCauTokenLamMoi yeuCau) {
        return taoKetQua(xacThucService.lamMoi(yeuCau.tokenLamMoi(), VAI_TRO_CHO_PHEP));
    }

    @PostMapping("/dang-xuat")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void dangXuat(@RequestBody YeuCauTokenLamMoi yeuCau) { xacThucService.dangXuat(yeuCau.tokenLamMoi()); }

    @PostMapping("/dang-ky")
    @ResponseStatus(HttpStatus.CREATED)
    public ThongTinNguoiDung dangKy(@RequestBody YeuCauDangKy yeuCau) {
        return xacThucService.dangKy(yeuCau);
    }

    @GetMapping("/toi")
    public ThongTinNguoiDung layThongTinCaNhan() { return xacThucService.layThongTinCaNhan(); }

    private static KetQuaDangNhap taoKetQua(XacThucService.PhienDangNhap phien) {
        var tokenLamMoi = phien.tokenLamMoi();
        return new KetQuaDangNhap(phien.token().value(), phien.token().expiresAt().toString(),
                tokenLamMoi == null ? null : tokenLamMoi.value(),
                tokenLamMoi == null ? null : tokenLamMoi.expiresAt().toString(), phien.nguoiDung());
    }

    public record YeuCauDangNhap(String tenDangNhap, String matKhau) {}
    public record YeuCauTokenLamMoi(String tokenLamMoi) {}
    public record KetQuaDangNhap(String token, String hetHanLuc, String tokenLamMoi, String tokenLamMoiHetHanLuc,
                                 ThongTinNguoiDung nguoiDung) {}

    public record YeuCauDangKy(String hoTen, String soCccd, String soDienThoai, String email, String matKhau,
                               Integer maTinh, String tenTinh, Integer maXa, String tenXa,
                               String diaChiChiTiet) {
        public YeuCauDangKy {
            hoTen = catKhoangTrang(hoTen);
            soCccd = catKhoangTrang(soCccd);
            soDienThoai = catKhoangTrang(soDienThoai);
            email = email == null ? null : email.trim().toLowerCase(Locale.ROOT);
            tenTinh = catKhoangTrang(tenTinh);
            tenXa = catKhoangTrang(tenXa);
            diaChiChiTiet = catKhoangTrang(diaChiChiTiet);
        }
        private static String catKhoangTrang(String s) { return s == null ? null : s.trim(); }
    }
}
