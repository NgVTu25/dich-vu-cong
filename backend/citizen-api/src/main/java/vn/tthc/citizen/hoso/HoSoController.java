/* API hồ sơ của người dân, cần JWT vai trò CITIZEN: API-CIT-002..009, API-CIT-017. */
package vn.tthc.citizen.hoso;

import org.springframework.core.io.InputStreamResource;
import vn.tthc.citizen.common.ApiException;
import jakarta.validation.Valid;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.springframework.beans.propertyeditors.StringTrimmerEditor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.multipart.MultipartHttpServletRequest;
import vn.tthc.citizen.tep.TepHoSoService;
import vn.tthc.citizen.hoso.HoSoDtos.HoSoChiTiet;
import vn.tthc.citizen.hoso.HoSoDtos.HoSoTomTat;
import vn.tthc.citizen.hoso.HoSoDtos.KetQuaTrang;
import vn.tthc.citizen.hoso.HoSoDtos.ThongTinTep;
import vn.tthc.citizen.hoso.HoSoDtos.YeuCauLietKe;
import vn.tthc.citizen.hoso.HoSoDtos.YeuCauNopBoSung;
import vn.tthc.citizen.hoso.HoSoDtos.YeuCauSuaHoSo;
import vn.tthc.citizen.hoso.HoSoDtos.YeuCauTaoHoSo;

@RestController
@RequestMapping("/api/ho-so")
public class HoSoController {

    private final HoSoService hoSoService;
    private final TepHoSoService tepHoSoService;
    private final NopHoSoService nopHoSoService;

    public HoSoController(HoSoService hoSoService, TepHoSoService tepHoSoService, NopHoSoService nopHoSoService) {
        this.hoSoService = hoSoService;
        this.tepHoSoService = tepHoSoService;
        this.nopHoSoService = nopHoSoService;
    }

    @GetMapping
    public KetQuaTrang<HoSoTomTat> layDanhSach(@Valid YeuCauLietKe yeuCau) { return hoSoService.layDanhSachCuaToi(yeuCau); }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public HoSoChiTiet taoNhap(@RequestBody YeuCauTaoHoSo yeuCau) {
        return hoSoService.taoNhap(yeuCau.maThuTuc(), yeuCau.duLieuToKhai(), yeuCau.phienBanBieuMau());
    }

    @PutMapping("/{id}")
    public HoSoChiTiet luuNhap(@PathVariable String id, @RequestBody YeuCauSuaHoSo yeuCau) {
        return hoSoService.luuNhap(docId(id, "hồ sơ"), yeuCau.duLieuToKhai());
    }

    @GetMapping("/{id}")
    public HoSoChiTiet layChiTiet(@PathVariable String id) { return hoSoService.layChiTiet(docId(id, "hồ sơ")); }

    @PostMapping("/{id}/nop")
    public HoSoChiTiet nop(@PathVariable String id) { return hoSoService.nop(docId(id, "hồ sơ")); }

    @PostMapping("/{id}/nop-bo-sung")
    public HoSoChiTiet nopBoSung(@PathVariable String id, @RequestBody(required = false) YeuCauNopBoSung yeuCau) {
        return hoSoService.nopBoSung(docId(id, "hồ sơ"), yeuCau == null ? null : yeuCau.ghiChu());
    }

    @PostMapping(path = "/{id}/nop", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public HoSoChiTiet nopMotLan(@PathVariable String id, @RequestPart(name = "hoSo", required = false) YeuCauTaoHoSo hoSo,
                                 MultipartHttpServletRequest yeuCau) throws IOException {
        var cacTep = new LinkedMultiValueMap<>(yeuCau.getMultiFileMap());
        cacTep.remove("hoSo");
        return nopHoSoService.nop(docId(id, "hồ sơ"), hoSo, cacTep);
    }

    @PostMapping(path = "/{id}/nop-bo-sung", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public HoSoChiTiet nopBoSungMotLan(@PathVariable String id,
                                       @RequestPart(name = "hoSo", required = false) YeuCauNopBoSung hoSo,
                                       MultipartHttpServletRequest yeuCau) throws IOException {
        var cacTep = new LinkedMultiValueMap<>(yeuCau.getMultiFileMap());
        cacTep.remove("hoSo");
        return nopHoSoService.nopBoSung(docId(id, "hồ sơ"), hoSo, cacTep);
    }

    @PostMapping(path = "/{id}/tep", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ThongTinTep taiTepLen(@PathVariable String id, @RequestParam(required = false) String maGiayTo,
                                 @RequestParam(required = false) MultipartFile tep) throws IOException {
        return tepHoSoService.taiLen(docId(id, "hồ sơ"), maGiayTo, tep);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void xoaHoSoNhap(@PathVariable String id) {
        tepHoSoService.xoaHoSoNhap(docId(id, "hồ sơ"));
    }

    @DeleteMapping("/{id}/tep/{idTep}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void xoaTep(@PathVariable String id, @PathVariable String idTep) {
        tepHoSoService.xoa(docId(id, "hồ sơ"), docId(idTep, "tệp đính kèm"));
    }

    @GetMapping("/{id}/tep/{idTep}")
    public ResponseEntity<InputStreamResource> taiTepVe(@PathVariable String id, @PathVariable String idTep) {
        var tep = tepHoSoService.taiVe(docId(id, "hồ sơ"), docId(idTep, "tệp đính kèm"));
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(tep.loaiTep()))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(tep.tenTep(), StandardCharsets.UTF_8).build().toString())
                .header("X-Content-Type-Options", "nosniff")
                .body(new InputStreamResource(tep.noiDung()));
    }

    /** Bỏ khoảng trắng hai đầu; chuỗi rỗng coi như không có. */
    @InitBinder("yeuCauLietKe")
    void chuanHoaChuoi(WebDataBinder binder) { binder.registerCustomEditor(String.class, new StringTrimmerEditor(true)); }

    /** ID sai định dạng trả 404 như không tồn tại. */
    private static UUID docId(String id, String doiTuong) {
        try {
            return UUID.fromString(id);
        } catch (IllegalArgumentException e) {
            throw ApiException.tao(HttpStatus.NOT_FOUND, "MSG-E010", doiTuong);
        }
    }
}
