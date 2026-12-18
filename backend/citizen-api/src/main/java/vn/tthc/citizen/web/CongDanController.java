/* API-CIT-010 – dữ liệu điền sẵn tờ khai của chính người đăng nhập (DD-API-CIT-010). QA-40: đường dẫn tạm giữ. */
package vn.tthc.citizen.web;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.tthc.citizen.service.DienSanService;
import vn.tthc.citizen.service.DienSanService.PrefillResponse;

@RestController
public class CongDanController {

    private final DienSanService prefill;

    public CongDanController(DienSanService prefill) {
        this.prefill = prefill;
    }

    @GetMapping("/api/citizen-registry/me/prefill")
    public PrefillResponse prefill(@RequestParam(required = false) String procedureCode) {
        return prefill.prefill(procedureCode);
    }
}
