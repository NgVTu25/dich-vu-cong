/** API-OFF-003: đối chiếu tờ khai của một hồ sơ với dữ liệu dân cư (F-OFF-013). */
package vn.tthc.officer.doichieu;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import vn.tthc.officer.common.Params;
import vn.tthc.officer.doichieu.DoiChieuDtos.DoiChieuHoSo;

@RestController
public class DoiChieuHoSoController {

    private final DoiChieuHoSoService doiChieuHoSoService;

    public DoiChieuHoSoController(DoiChieuHoSoService doiChieuHoSoService) {
        this.doiChieuHoSoService = doiChieuHoSoService;
    }

    @GetMapping("/api/ho-so/{id}/doi-chieu")
    public DoiChieuHoSo doiChieu(@PathVariable String id) {
        return doiChieuHoSoService.doiChieu(Params.layThamSoUuid(id, "hồ sơ"));
    }
}
