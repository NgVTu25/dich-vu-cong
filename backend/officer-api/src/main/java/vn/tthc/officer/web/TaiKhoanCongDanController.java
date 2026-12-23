/** API duyệt tài khoản người dân: API-OFF-005, 006, 007, 011 (F-OFF-014). */
package vn.tthc.officer.web;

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
import vn.tthc.officer.domain.NguoiDungStatus;
import vn.tthc.officer.service.TaiKhoanCongDanService;
import vn.tthc.officer.web.TaiKhoanCongDanDtos.AccountDetail;
import vn.tthc.officer.web.TaiKhoanCongDanDtos.AccountRow;
import vn.tthc.officer.web.TaiKhoanCongDanDtos.AutoRejectAccountsResponse;
import vn.tthc.officer.web.TaiKhoanCongDanDtos.ReviewRequest;

@RestController
@RequestMapping("/api/tai-khoan-cong-dan")
public class TaiKhoanCongDanController {

    private final TaiKhoanCongDanService taiKhoanCongDanService;
    private final MessageSource messages;

    public TaiKhoanCongDanController(TaiKhoanCongDanService taiKhoanCongDanService, MessageSource messages) {
        this.taiKhoanCongDanService = taiKhoanCongDanService;
        this.messages = messages;
    }

    @GetMapping
    public PageResult<AccountRow> layDanhSach(
            @RequestParam(name = "status", required = false) String trangThaiTho,
            @RequestParam(name = "page", required = false) String trangTho,
            @RequestParam(name = "size", required = false) String kichThuocTho) {
        Map<String, String> loiTruong = new LinkedHashMap<>();
        NguoiDungStatus trangThai = Params.layThamSoEnum(trangThaiTho, NguoiDungStatus.PENDING, NguoiDungStatus.class,
                "status", "Trạng thái", loiTruong, messages);
        int trang = Params.layThamSoNguyen(trangTho, 0, 0, Integer.MAX_VALUE, "page", "Trang", loiTruong, messages);
        int kichThuoc = Params.layThamSoNguyen(kichThuocTho, 20, 1, 100, "size", "Số dòng", loiTruong, messages);
        if (!loiTruong.isEmpty()) {
            throw ApiException.duLieuKhongHopLe(loiTruong);
        }
        return taiKhoanCongDanService.layDanhSach(trangThai, trang, kichThuoc);
    }

    @GetMapping("/{id}")
    public AccountDetail layChiTiet(@PathVariable String id) {
        return taiKhoanCongDanService.layChiTiet(Params.layThamSoUuid(id, "tài khoản"));
    }

    @PostMapping("/auto-reject-mismatch")
    public AutoRejectAccountsResponse tuDongTuChoiKhongKhop() {
        return taiKhoanCongDanService.tuDongTuChoiKhongKhop();
    }

    @PostMapping("/{id}/review")
    public AccountDetail xetDuyet(@PathVariable String id, @RequestBody(required = false) ReviewRequest yeuCau) {
        var maTaiKhoan = Params.layThamSoUuid(id, "tài khoản");
        String quyetDinh = yeuCau == null ? null : yeuCau.decision();
        String ghiChu = yeuCau == null ? null : yeuCau.note();
        Map<String, String> loiTruong = new LinkedHashMap<>();
        if (!"APPROVE".equals(quyetDinh) && !"REJECT".equals(quyetDinh)) {
            loiTruong.put("decision", messages.getMessage("MSG-E008", new Object[] {"quyết định"}, Params.VI));
        }
        String lyDo = ghiChu == null ? "" : ghiChu.strip();
        if ("REJECT".equals(quyetDinh) && lyDo.isEmpty()) {
            loiTruong.put("note", messages.getMessage("MSG-E001", new Object[] {"Lý do từ chối"}, Params.VI));
        } else if (lyDo.length() > 500) {
            loiTruong.put("note", messages.getMessage("MSG-E007", new Object[] {"Lý do", 500}, Params.VI));
        }
        if (!loiTruong.isEmpty()) {
            throw ApiException.duLieuKhongHopLe(loiTruong);
        }
        return taiKhoanCongDanService.xetDuyet(maTaiKhoan, quyetDinh, lyDo.isEmpty() ? null : lyDo);
    }
}
