/** API duyệt tài khoản người dân: API-OFF-005, 006, 007, 011 (F-OFF-014). */
package vn.tthc.officer.taikhoan;

import vn.tthc.officer.common.ApiException;
import vn.tthc.officer.common.CurrentUser;
import vn.tthc.officer.common.KetQuaTrang;
import vn.tthc.officer.common.Params;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.context.MessageSource;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.tthc.officer.nhatky.DongNhatKy;
import vn.tthc.officer.nhatky.ThaoTac;
import vn.tthc.officer.nhatky.NhatKyThaoTacService;
import vn.tthc.officer.taikhoan.TaiKhoanCongDanDtos.KetQuaTuDongTuChoi;
import vn.tthc.officer.taikhoan.TaiKhoanCongDanDtos.TaiKhoanChiTiet;
import vn.tthc.officer.taikhoan.TaiKhoanCongDanDtos.TaiKhoanTomTat;
import vn.tthc.officer.taikhoan.TaiKhoanCongDanDtos.YeuCauXetDuyet;

@RestController
@RequestMapping("/api/tai-khoan-cong-dan")
public class TaiKhoanCongDanController {

    private final TaiKhoanCongDanService taiKhoanCongDanService;
    private final MessageSource messages;
    private final NhatKyThaoTacService nhatKy;

    public TaiKhoanCongDanController(TaiKhoanCongDanService taiKhoanCongDanService, MessageSource messages,
                                     NhatKyThaoTacService nhatKy) {
        this.taiKhoanCongDanService = taiKhoanCongDanService;
        this.messages = messages;
        this.nhatKy = nhatKy;
    }

    @GetMapping
    public KetQuaTrang<TaiKhoanTomTat> layDanhSach(
            @RequestParam(name = "trangThai", required = false) String trangThaiTho,
            @RequestParam(name = "trang", required = false) String trangTho,
            @RequestParam(name = "kichThuoc", required = false) String kichThuocTho) {
        Map<String, String> loiTruong = new LinkedHashMap<>();
        TrangThaiNguoiDung trangThai = Params.layThamSoEnum(trangThaiTho, TrangThaiNguoiDung.PENDING, TrangThaiNguoiDung.class,
                "trangThai", "Trạng thái", loiTruong, messages);
        int trang = Params.layThamSoNguyen(trangTho, 0, 0, Integer.MAX_VALUE, "trang", "Trang", loiTruong, messages);
        int kichThuoc = Params.layThamSoNguyen(kichThuocTho, 20, 1, 100, "kichThuoc", "Số dòng", loiTruong, messages);
        if (!loiTruong.isEmpty()) {
            throw ApiException.duLieuKhongHopLe(loiTruong);
        }
        var ketQua = taiKhoanCongDanService.layDanhSach(trangThai, trang, kichThuoc);
        nhatKy.ghiSau(DongNhatKy.veTaiKhoan(ThaoTac.ACCOUNT_LIST, CurrentUser.layMaNguoiDung(), null, null));
        return ketQua;
    }

    @GetMapping("/{id}")
    public TaiKhoanChiTiet layChiTiet(@PathVariable String id) {
        var maTaiKhoan = Params.layThamSoUuid(id, "tài khoản");
        var chiTiet = taiKhoanCongDanService.layChiTiet(maTaiKhoan);
        nhatKy.ghiSau(DongNhatKy.veTaiKhoan(ThaoTac.ACCOUNT_VIEW, CurrentUser.layMaNguoiDung(), maTaiKhoan, null));
        return chiTiet;
    }

    @PostMapping("/tu-dong-tu-choi")
    public KetQuaTuDongTuChoi tuDongTuChoiKhongKhop() {
        return taiKhoanCongDanService.tuDongTuChoiKhongKhop();
    }

    @PostMapping("/{id}/xet-duyet")
    public TaiKhoanChiTiet xetDuyet(@PathVariable String id, @RequestBody(required = false) YeuCauXetDuyet yeuCau) {
        var maTaiKhoan = Params.layThamSoUuid(id, "tài khoản");
        String quyetDinh = yeuCau == null ? null : yeuCau.quyetDinh();
        String ghiChu = yeuCau == null ? null : yeuCau.ghiChu();
        Map<String, String> loiTruong = new LinkedHashMap<>();
        if (!"APPROVE".equals(quyetDinh) && !"REJECT".equals(quyetDinh)) {
            loiTruong.put("quyetDinh", messages.getMessage("MSG-E008", new Object[] {"quyết định"}, Params.VI));
        }
        String lyDo = ghiChu == null ? "" : ghiChu.strip();
        if ("REJECT".equals(quyetDinh) && lyDo.isEmpty()) {
            loiTruong.put("ghiChu", messages.getMessage("MSG-E001", new Object[] {"Lý do từ chối"}, Params.VI));
        } else if (lyDo.length() > 500) {
            loiTruong.put("ghiChu", messages.getMessage("MSG-E007", new Object[] {"Lý do", 500}, Params.VI));
        }
        if (!loiTruong.isEmpty()) {
            throw ApiException.duLieuKhongHopLe(loiTruong);
        }
        return taiKhoanCongDanService.xetDuyet(maTaiKhoan, quyetDinh, lyDo.isEmpty() ? null : lyDo);
    }
}
