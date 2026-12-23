/* API danh mục và chi tiết thủ tục, xem được khi chưa đăng nhập: API-CIT-014, API-CIT-015 (F-CIT-003). */
package vn.tthc.citizen.web;

import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.tthc.citizen.service.ThuTucService;
import vn.tthc.citizen.web.ThuTucDtos.ProcedureDetail;
import vn.tthc.citizen.web.ThuTucDtos.ProcedureRow;

@RestController
@RequestMapping("/api/procedures")
public class ThuTucController {

    private final ThuTucService thuTucService;

    public ThuTucController(ThuTucService thuTucService) { this.thuTucService = thuTucService; }

    @GetMapping
    public List<ProcedureRow> layDanhSach() { return thuTucService.layDanhSach(); }

    @GetMapping("/{code}")
    public ProcedureDetail layChiTiet(@PathVariable("code") String maThuTuc) { return thuTucService.layChiTiet(maThuTuc); }
}
