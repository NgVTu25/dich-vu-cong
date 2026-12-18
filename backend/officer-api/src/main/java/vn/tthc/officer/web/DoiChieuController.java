/* Đối chiếu tờ khai với dữ liệu dân cư phía cán bộ (API-OFF-003, DD-API-OFF-003). */
package vn.tthc.officer.web;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.tthc.officer.service.DoiChieuService;
import vn.tthc.officer.web.DoiChieuDtos.VerificationResult;

@RestController
@RequestMapping("/api/applications")
public class DoiChieuController {

    private final DoiChieuService verification;

    public DoiChieuController(DoiChieuService verification) {
        this.verification = verification;
    }

    @GetMapping("/{id}/verification")
    public VerificationResult verify(@PathVariable String id) {
        return verification.verify(Params.uuid(id, "hồ sơ"));
    }
}
