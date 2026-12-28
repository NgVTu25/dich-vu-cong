/* API phiên bản biểu mẫu, chỉ ADMIN (SecurityConfig): API-OFF-016..019. */
package vn.tthc.officer.web;

import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.tthc.officer.service.BieuMauService;
import vn.tthc.officer.web.BieuMauDtos.KetQuaLuuBieuMau;
import vn.tthc.officer.web.BieuMauDtos.PhienBanChiTiet;
import vn.tthc.officer.web.BieuMauDtos.ThuTucBieuMau;
import vn.tthc.officer.web.BieuMauDtos.YeuCauLuuBieuMau;

@RestController
@RequestMapping("/api/thu-tuc")
public class BieuMauController {

    private final BieuMauService bieuMauService;

    public BieuMauController(BieuMauService bieuMauService) { this.bieuMauService = bieuMauService; }

    @GetMapping
    public List<ThuTucBieuMau> layDanhSach() { return bieuMauService.layDanhSach(); }

    @GetMapping("/{maThuTuc}/phien-ban/{phienBan}")
    public PhienBanChiTiet layPhienBan(@PathVariable String maThuTuc, @PathVariable String phienBan) {
        return bieuMauService.layPhienBan(maThuTuc, phienBan);
    }

    @PostMapping("/{maThuTuc}/phien-ban")
    @ResponseStatus(HttpStatus.CREATED)
    public KetQuaLuuBieuMau luuPhienBan(@PathVariable String maThuTuc, @RequestBody YeuCauLuuBieuMau yeuCau) {
        return new KetQuaLuuBieuMau(bieuMauService.luuPhienBan(maThuTuc, yeuCau.bieuMau()));
    }

    @PostMapping("/{maThuTuc}/phien-ban/{phienBan}/kich-hoat")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void kichHoat(@PathVariable String maThuTuc, @PathVariable String phienBan) {
        bieuMauService.kichHoat(maThuTuc, phienBan);
    }

    @DeleteMapping("/{maThuTuc}/phien-ban/{phienBan}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void xoaBanNhap(@PathVariable String maThuTuc, @PathVariable String phienBan) {
        bieuMauService.xoaBanNhap(maThuTuc, phienBan);
    }
}
