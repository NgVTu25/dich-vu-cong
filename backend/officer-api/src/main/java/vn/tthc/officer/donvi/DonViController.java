/** API quản trị đơn vị và địa bàn phụ trách, chỉ ADMIN: API-OFF-023 (F-OFF-017). */
package vn.tthc.officer.donvi;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.context.MessageSource;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.tthc.officer.common.ApiException;
import vn.tthc.officer.common.KetQuaTrang;
import vn.tthc.officer.common.Params;
import vn.tthc.officer.donvi.DonViService.DiaBan;
import vn.tthc.officer.donvi.DonViService.DonVi;

@RestController
@RequestMapping("/api/don-vi")
public class DonViController {

    private final DonViService donViService;
    private final MessageSource messages;

    public DonViController(DonViService donViService, MessageSource messages) {
        this.donViService = donViService;
        this.messages = messages;
    }

    public record YeuCauDonVi(String maDonVi, String tenDonVi, String loaiDonVi, Integer maTinh, Integer maXa,
                              Boolean dangHoatDong) {}

    public record YeuCauDiaBan(List<DiaBan> diaBan) {}

    public record MaDonViMoi(UUID id) {}

    @GetMapping
    public KetQuaTrang<DonVi> layDanhSach(
            @RequestParam(name = "trang", required = false) String trangTho,
            @RequestParam(name = "kichThuoc", required = false) String kichThuocTho,
            @RequestParam(name = "tuKhoa", required = false, defaultValue = "") String tuKhoaTho) {
        Map<String, String> loiTruong = new LinkedHashMap<>();
        int trang = Params.layThamSoNguyen(trangTho, 0, 0, Integer.MAX_VALUE, "trang", "Trang", loiTruong, messages);
        int kichThuoc = Params.layThamSoNguyen(kichThuocTho, 20, 1, 100, "kichThuoc", "Số dòng", loiTruong, messages);
        String tuKhoa = tuKhoaTho.strip();
        if (tuKhoa.length() > 100) {
            loiTruong.put("tuKhoa", messages.getMessage("MSG-E007", new Object[] {"Từ khóa", 100}, Params.VI));
        }
        if (!loiTruong.isEmpty()) {
            throw ApiException.duLieuKhongHopLe(loiTruong);
        }
        return donViService.layDanhSach(tuKhoa, trang, kichThuoc);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MaDonViMoi tao(@RequestBody YeuCauDonVi yeuCau) {
        return new MaDonViMoi(donViService.tao(yeuCau));
    }

    @PutMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void sua(@PathVariable String id, @RequestBody YeuCauDonVi yeuCau) {
        donViService.sua(Params.layThamSoUuid(id, "đơn vị"), yeuCau);
    }

    @PutMapping("/{id}/dia-ban")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void luuDiaBan(@PathVariable String id, @RequestBody YeuCauDiaBan yeuCau) {
        donViService.luuDiaBan(Params.layThamSoUuid(id, "đơn vị"), yeuCau.diaBan());
    }
}
