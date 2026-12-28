/* API-CIT-010 – dữ liệu điền sẵn tờ khai của chính người đăng nhập (DD-API-CIT-010). */
package vn.tthc.citizen.web;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.tthc.citizen.service.DienSanService;
import vn.tthc.citizen.service.DienSanService.KetQuaDienSan;

@RestController
public class CongDanController {

    private final DienSanService dienSanService;

    public CongDanController(DienSanService dienSanService) {
        this.dienSanService = dienSanService;
    }

    @GetMapping("/api/du-lieu-dan-cu/toi/dien-san")
    public KetQuaDienSan layDienSan(@RequestParam(required = false) String maThuTuc) {
        return dienSanService.layDienSan(maThuTuc);
    }
}
