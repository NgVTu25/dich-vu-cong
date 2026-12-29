/* Thống kê hồ sơ theo thủ tục và trạng thái, chỉ ADMIN (SecurityConfig): API-OFF-021. */
package vn.tthc.officer.web;

import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.tthc.officer.service.ThongKeService;
import vn.tthc.officer.service.ThongKeService.ThongKeThuTuc;

@RestController
@RequestMapping("/api/thong-ke")
public class ThongKeController {

    private final ThongKeService thongKeService;

    public ThongKeController(ThongKeService thongKeService) { this.thongKeService = thongKeService; }

    @GetMapping("/ho-so")
    public Map<String, List<ThongKeThuTuc>> layThongKeHoSo() {
        return Map.of("danhSach", thongKeService.layThongKeHoSo());
    }
}
