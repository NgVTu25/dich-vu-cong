/** API tra cứu nhật ký thao tác: API-OFF-020 (F-OFF-016). Chỉ ADMIN, chặn ở SecurityConfig. */
package vn.tthc.officer.nhatky;

import vn.tthc.officer.common.ApiException;
import vn.tthc.officer.common.KetQuaTrang;
import vn.tthc.officer.common.Params;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.context.MessageSource;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.tthc.officer.nhatky.NhatKyDtos.NhatKy;

@RestController
@RequestMapping("/api/nhat-ky")
public class NhatKyController {

    private static final ZoneId GIO_VN = ZoneId.of("Asia/Ho_Chi_Minh");

    private final TraCuuNhatKyService traCuuNhatKyService;
    private final MessageSource messages;

    public NhatKyController(TraCuuNhatKyService traCuuNhatKyService, MessageSource messages) {
        this.traCuuNhatKyService = traCuuNhatKyService;
        this.messages = messages;
    }

    @GetMapping
    public KetQuaTrang<NhatKy> layDanhSach(
            @RequestParam(defaultValue = "") String nguoi,
            @RequestParam(name = "thaoTac", required = false) String thaoTacTho,
            @RequestParam(name = "tuNgay", required = false) String tuNgayTho,
            @RequestParam(name = "denNgay", required = false) String denNgayTho,
            @RequestParam(name = "trang", required = false) String trangTho,
            @RequestParam(name = "kichThuoc", required = false) String kichThuocTho) {
        Map<String, String> loiTruong = new LinkedHashMap<>();
        if (nguoi.strip().length() > 100) {
            loiTruong.put("nguoi", messages.getMessage("MSG-E007", new Object[] {"Người", "100"}, Params.VI));
        }
        ThaoTac thaoTac = Params.layThamSoEnum(thaoTacTho, null, ThaoTac.class, "thaoTac", "Loại thao tác", loiTruong, messages);
        LocalDate homNay = LocalDate.now(GIO_VN);
        LocalDate tuNgay = layNgay(tuNgayTho, homNay.minusDays(6), "tuNgay", "Từ ngày", loiTruong);
        LocalDate denNgay = layNgay(denNgayTho, homNay, "denNgay", "Đến ngày", loiTruong);
        if (tuNgay != null && denNgay != null && denNgay.isBefore(tuNgay)) {
            loiTruong.put("denNgay", messages.getMessage("MSG-E031", null, Params.VI));
        }
        int trang = Params.layThamSoNguyen(trangTho, 0, 0, Integer.MAX_VALUE, "trang", "Trang", loiTruong, messages);
        int kichThuoc = Params.layThamSoNguyen(kichThuocTho, 20, 1, 100, "kichThuoc", "Số dòng", loiTruong, messages);
        if (!loiTruong.isEmpty()) {
            throw ApiException.duLieuKhongHopLe(loiTruong);
        }
        // Ngày theo giờ VN, tính cả hết ngày "đến".
        return traCuuNhatKyService.layDanhSach(nguoi.strip(), thaoTac, tuNgay.atStartOfDay(GIO_VN).toInstant(),
                denNgay.plusDays(1).atStartOfDay(GIO_VN).toInstant(), trang, kichThuoc);
    }

    /** Trả null khi sai, lỗi đã được ghi vào loiTruong. */
    private LocalDate layNgay(String giaTriTho, LocalDate macDinh, String tenThamSo, String nhan,
                              Map<String, String> loiTruong) {
        if (giaTriTho == null || giaTriTho.isBlank()) return macDinh;
        try {
            LocalDate ngay = LocalDate.parse(giaTriTho.strip());
            if (ngay.getYear() >= 2000 && ngay.getYear() <= 2100) return ngay;
        } catch (DateTimeException ignored) {
        }
        loiTruong.put(tenThamSo, messages.getMessage("MSG-E002", new Object[] {nhan}, Params.VI));
        return null;
    }
}
