/* API hồ sơ của người dân, cần JWT vai trò CITIZEN: API-CIT-002..009. */
package vn.tthc.citizen.web;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.context.MessageSource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import vn.tthc.citizen.domain.TrangThaiHoSo;
import vn.tthc.citizen.service.HoSoService;
import vn.tthc.citizen.service.TepHoSoService;
import vn.tthc.citizen.web.HoSoDtos.HoSoChiTiet;
import vn.tthc.citizen.web.HoSoDtos.HoSoTomTat;
import vn.tthc.citizen.web.HoSoDtos.KetQuaTrang;
import vn.tthc.citizen.web.HoSoDtos.ThongTinTep;
import vn.tthc.citizen.web.HoSoDtos.YeuCauSuaHoSo;
import vn.tthc.citizen.web.HoSoDtos.YeuCauTaoHoSo;

@RestController
@RequestMapping("/api/ho-so")
public class HoSoController {

    private final HoSoService hoSoService;
    private final TepHoSoService tepHoSoService;
    private final MessageSource messages;

    public HoSoController(HoSoService hoSoService, TepHoSoService tepHoSoService, MessageSource messages) {
        this.hoSoService = hoSoService;
        this.tepHoSoService = tepHoSoService;
        this.messages = messages;
    }

    @GetMapping
    public KetQuaTrang<HoSoTomTat> layDanhSach(
            @RequestParam(name = "trangThai", required = false) String trangThaiTho,
            @RequestParam(required = false) String maThuTuc, @RequestParam(required = false) String maHoSo,
            @RequestParam(name = "trang", required = false) String trangTho,
            @RequestParam(name = "kichThuoc", required = false) String kichThuocTho) {
        Map<String, String> loiTruong = new LinkedHashMap<>();
        TrangThaiHoSo trangThai = null;
        if (boTrong(trangThaiTho) != null) {
            try {
                trangThai = TrangThaiHoSo.valueOf(trangThaiTho.trim());
            } catch (IllegalArgumentException e) {
                loiTruong.put("trangThai", loiDinhDang("Trạng thái"));
            }
        }
        int trang = docSoNguyen(trangTho, 0, 0, Integer.MAX_VALUE, "trang", "Trang", loiTruong);
        int kichThuoc = docSoNguyen(kichThuocTho, 20, 1, 100, "kichThuoc", "Số dòng mỗi trang", loiTruong);
        if (!loiTruong.isEmpty()) throw ApiException.duLieuKhongHopLe(loiTruong);
        return hoSoService.layDanhSachCuaToi(trangThai, boTrong(maThuTuc), boTrong(maHoSo), trang, kichThuoc);
    }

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

    @PostMapping("/{id}/nop")
    public HoSoChiTiet nop(@PathVariable String id) { return hoSoService.nop(docId(id, "hồ sơ")); }

    @PostMapping(path = "/{id}/tep", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ThongTinTep taiTepLen(@PathVariable String id, @RequestParam(required = false) String maGiayTo,
                                 @RequestParam(required = false) MultipartFile tep) throws IOException {
        return tepHoSoService.taiLen(docId(id, "hồ sơ"), maGiayTo, tep == null ? null : tep.getOriginalFilename(),
                tep == null ? null : tep.getBytes());
    }

    @DeleteMapping("/{id}/tep/{idTep}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void xoaTep(@PathVariable String id, @PathVariable String idTep) {
        tepHoSoService.xoa(docId(id, "hồ sơ"), docId(idTep, "tệp đính kèm"));
    }

    @GetMapping("/{id}/tep/{idTep}")
    public ResponseEntity<byte[]> taiTepVe(@PathVariable String id, @PathVariable String idTep) {
        var tep = tepHoSoService.taiVe(docId(id, "hồ sơ"), docId(idTep, "tệp đính kèm"));
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(tep.loaiTep()))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(tep.tenTep(), StandardCharsets.UTF_8).build().toString())
                .header("X-Content-Type-Options", "nosniff")
                .body(tep.noiDung());
    }

    private int docSoNguyen(String giaTriTho, int macDinh, int toiThieu, int toiDa, String tenThamSo, String nhan,
                            Map<String, String> loiTruong) {
        if (boTrong(giaTriTho) == null) return macDinh;
        try {
            int giaTri = Integer.parseInt(giaTriTho.trim());
            if (giaTri >= toiThieu && giaTri <= toiDa) return giaTri;
        } catch (NumberFormatException ignored) {
        }
        loiTruong.put(tenThamSo, loiDinhDang(nhan));
        return macDinh;
    }

    private String loiDinhDang(String nhan) {
        return messages.getMessage("MSG-E002", new Object[] {nhan}, Locale.forLanguageTag("vi"));
    }

    private static String boTrong(String giaTri) { return giaTri == null || giaTri.isBlank() ? null : giaTri.trim(); }

    /** ID sai định dạng trả 404 như không tồn tại. */
    private static UUID docId(String id, String doiTuong) {
        try {
            return UUID.fromString(id);
        } catch (IllegalArgumentException e) {
            throw ApiException.tao(HttpStatus.NOT_FOUND, "MSG-E010", doiTuong);
        }
    }
}
