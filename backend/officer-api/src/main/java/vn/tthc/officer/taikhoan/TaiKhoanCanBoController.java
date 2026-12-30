/** API quản trị tài khoản cán bộ, chỉ ADMIN: API-OFF-023..027 (F-OFF-008). */
package vn.tthc.officer.taikhoan;

import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.context.MessageSource;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.tthc.officer.common.ApiException;
import vn.tthc.officer.common.KetQuaTrang;
import vn.tthc.officer.common.Params;
import vn.tthc.officer.nhatky.DongNhatKy;
import vn.tthc.officer.nhatky.NhatKyThaoTacService;
import vn.tthc.officer.nhatky.ThaoTac;
import vn.tthc.officer.taikhoan.TaiKhoanCanBoService.TaiKhoanCanBo;
import vn.tthc.officer.common.CurrentUser;

@RestController
@RequestMapping("/api/tai-khoan-can-bo")
public class TaiKhoanCanBoController {

    private final TaiKhoanCanBoService taiKhoanCanBoService;
    private final MessageSource messages;
    private final NhatKyThaoTacService nhatKy;

    public TaiKhoanCanBoController(TaiKhoanCanBoService taiKhoanCanBoService, MessageSource messages,
                                  NhatKyThaoTacService nhatKy) {
        this.taiKhoanCanBoService = taiKhoanCanBoService;
        this.messages = messages;
        this.nhatKy = nhatKy;
    }

    public record YeuCauTaoCanBo(String tenDangNhap, String hoTen, String donVi, String matKhau) {}

    public record YeuCauDatLaiMatKhau(String matKhau) {}

    @GetMapping
    public KetQuaTrang<TaiKhoanCanBo> layDanhSach(
            @RequestParam(name = "trang", required = false) String trangTho,
            @RequestParam(name = "kichThuoc", required = false) String kichThuocTho) {
        Map<String, String> loiTruong = new LinkedHashMap<>();
        int trang = Params.layThamSoNguyen(trangTho, 0, 0, Integer.MAX_VALUE, "trang", "Trang", loiTruong, messages);
        int kichThuoc = Params.layThamSoNguyen(kichThuocTho, 20, 1, 100, "kichThuoc", "Số dòng", loiTruong, messages);
        if (!loiTruong.isEmpty()) {
            throw ApiException.duLieuKhongHopLe(loiTruong);
        }
        var ketQua = taiKhoanCanBoService.layDanhSach(trang, kichThuoc);
        nhatKy.ghiSau(DongNhatKy.veTaiKhoan(ThaoTac.ACCOUNT_LIST, CurrentUser.layMaNguoiDung(), null, null));
        return ketQua;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void tao(@RequestBody YeuCauTaoCanBo yeuCau) {
        taiKhoanCanBoService.tao(yeuCau.tenDangNhap(), yeuCau.hoTen(), yeuCau.donVi(), yeuCau.matKhau());
    }

    @PostMapping("/{id}/khoa")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void khoa(@PathVariable String id) {
        taiKhoanCanBoService.khoa(Params.layThamSoUuid(id, "tài khoản"));
    }

    @PostMapping("/{id}/mo-khoa")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void moKhoa(@PathVariable String id) {
        taiKhoanCanBoService.moKhoa(Params.layThamSoUuid(id, "tài khoản"));
    }

    @PostMapping("/{id}/dat-lai-mat-khau")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void datLaiMatKhau(@PathVariable String id, @RequestBody YeuCauDatLaiMatKhau yeuCau) {
        taiKhoanCanBoService.datLaiMatKhau(Params.layThamSoUuid(id, "tài khoản"), yeuCau.matKhau());
    }
}
