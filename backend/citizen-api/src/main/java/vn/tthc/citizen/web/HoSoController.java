/* API hồ sơ của người dân, cần JWT vai trò CITIZEN: API-CIT-002, API-CIT-003, API-CIT-009. */
package vn.tthc.citizen.web;

import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.tthc.citizen.service.HoSoService;
import vn.tthc.citizen.web.HoSoDtos.HoSoChiTiet;
import vn.tthc.citizen.web.HoSoDtos.YeuCauSuaHoSo;
import vn.tthc.citizen.web.HoSoDtos.YeuCauTaoHoSo;

@RestController
@RequestMapping("/api/ho-so")
public class HoSoController {

    private final HoSoService hoSoService;

    public HoSoController(HoSoService hoSoService) { this.hoSoService = hoSoService; }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public HoSoChiTiet taoNhap(@RequestBody YeuCauTaoHoSo yeuCau) {
        return hoSoService.taoNhap(yeuCau.maThuTuc(), yeuCau.duLieuToKhai());
    }

    @PutMapping("/{id}")
    public HoSoChiTiet luuNhap(@PathVariable String id, @RequestBody YeuCauSuaHoSo yeuCau) {
        return hoSoService.luuNhap(docId(id, "hồ sơ"), yeuCau.duLieuToKhai());
    }

    @GetMapping("/{id}")
    public HoSoChiTiet layChiTiet(@PathVariable String id) { return hoSoService.layChiTiet(docId(id, "hồ sơ")); }

    /** ID sai định dạng trả 404 như không tồn tại. */
    private static UUID docId(String id, String doiTuong) {
        try {
            return UUID.fromString(id);
        } catch (IllegalArgumentException e) {
            throw ApiException.tao(HttpStatus.NOT_FOUND, "MSG-E010", doiTuong);
        }
    }
}
