/** API-OFF-003: đối chiếu tờ khai của một hồ sơ với dữ liệu dân cư (F-OFF-013). */
package vn.tthc.officer.doichieu;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import vn.tthc.officer.common.Params;
import vn.tthc.officer.doichieu.DoiChieuDtos.DoiChieuHoSo;
import vn.tthc.officer.nhatky.DongNhatKy;
import vn.tthc.officer.nhatky.NhatKyThaoTacService;
import vn.tthc.officer.nhatky.ThaoTac;
import vn.tthc.officer.common.CurrentUser;

@RestController
public class DoiChieuHoSoController {

    private final DoiChieuHoSoService doiChieuHoSoService;

    private final NhatKyThaoTacService nhatKy;

    public DoiChieuHoSoController(DoiChieuHoSoService doiChieuHoSoService, NhatKyThaoTacService nhatKy) {
        this.doiChieuHoSoService = doiChieuHoSoService;
        this.nhatKy = nhatKy;
    }

    @GetMapping("/api/ho-so/{id}/doi-chieu")
    public DoiChieuHoSo doiChieu(@PathVariable String id) {
        var maHoSo = Params.layThamSoUuid(id, "hồ sơ");
        var ketQua = doiChieuHoSoService.doiChieu(maHoSo);
        // Kết quả chứa dữ liệu dân cư nên lần xem cũng phải vào nhật ký (F-CM-007).
        nhatKy.ghiSau(DongNhatKy.veHoSo(ThaoTac.APPLICATION_VIEW, CurrentUser.layMaNguoiDung(), maHoSo, "DOI_CHIEU"));
        return ketQua;
    }
}
