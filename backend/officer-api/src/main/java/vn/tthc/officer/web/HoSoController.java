/** API hồ sơ phía cán bộ: API-OFF-001, 002, 004, 008 (F-OFF-002, F-OFF-003, F-OFF-004). */
package vn.tthc.officer.web;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.context.MessageSource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.tthc.officer.domain.TrangThaiHoSo;
import vn.tthc.officer.service.TraCuuHoSoService;
import vn.tthc.officer.service.XuLyHoSoService;
import vn.tthc.officer.web.HoSoDtos.HoSoChiTiet;
import vn.tthc.officer.web.HoSoDtos.HoSoTomTat;

@RestController
@RequestMapping("/api/ho-so")
public class HoSoController {

    private static final String MOI_TRANG_THAI = "ALL";

    private final TraCuuHoSoService traCuuHoSoService;
    private final XuLyHoSoService xuLyHoSoService;
    private final MessageSource messages;

    public HoSoController(TraCuuHoSoService traCuuHoSoService, XuLyHoSoService xuLyHoSoService, MessageSource messages) {
        this.traCuuHoSoService = traCuuHoSoService;
        this.xuLyHoSoService = xuLyHoSoService;
        this.messages = messages;
    }

    @GetMapping
    public KetQuaTrang<HoSoTomTat> layDanhSach(
            @RequestParam(name = "trangThai", required = false) String trangThaiTho,
            @RequestParam(name = "trang", required = false) String trangTho,
            @RequestParam(name = "kichThuoc", required = false) String kichThuocTho) {
        Map<String, String> loiTruong = new LinkedHashMap<>();
        TrangThaiHoSo trangThai = MOI_TRANG_THAI.equals(trangThaiTho) ? null
                : Params.layThamSoEnum(trangThaiTho, TrangThaiHoSo.SUBMITTED, TrangThaiHoSo.class,
                        "trangThai", "Trạng thái", loiTruong, messages);
        int trang = Params.layThamSoNguyen(trangTho, 0, 0, Integer.MAX_VALUE, "trang", "Trang", loiTruong, messages);
        int kichThuoc = Params.layThamSoNguyen(kichThuocTho, 20, 1, 100, "kichThuoc", "Số dòng", loiTruong, messages);
        if (!loiTruong.isEmpty()) {
            throw ApiException.duLieuKhongHopLe(loiTruong);
        }
        return traCuuHoSoService.layDanhSach(trangThai, trang, kichThuoc);
    }

    @GetMapping("/{id}")
    public HoSoChiTiet layChiTiet(@PathVariable String id) {
        return traCuuHoSoService.layChiTiet(Params.layThamSoUuid(id, "hồ sơ"));
    }

    @PostMapping("/{id}/tiep-nhan")
    public HoSoChiTiet tiepNhan(@PathVariable String id) {
        return xuLyHoSoService.tiepNhan(Params.layThamSoUuid(id, "hồ sơ"));
    }

    @GetMapping("/{id}/tep/{idTep}")
    public ResponseEntity<byte[]> taiTep(@PathVariable String id, @PathVariable String idTep) {
        var tep = traCuuHoSoService.taiTep(Params.layThamSoUuid(id, "tệp đính kèm"),
                Params.layThamSoUuid(idTep, "tệp đính kèm"));
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(tep.loaiTep()))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(tep.tenTep(), StandardCharsets.UTF_8).build().toString())
                .body(tep.noiDung());
    }
}
