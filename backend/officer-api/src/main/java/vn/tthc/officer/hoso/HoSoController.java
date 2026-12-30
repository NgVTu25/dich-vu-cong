/** API hồ sơ phía cán bộ: API-OFF-001, 002, 004, 008, 009 (F-OFF-002..F-OFF-007). */
package vn.tthc.officer.hoso;

import org.springframework.core.io.InputStreamResource;
import vn.tthc.officer.common.ApiException;
import vn.tthc.officer.common.CurrentUser;
import vn.tthc.officer.common.KetQuaTrang;
import vn.tthc.officer.common.Params;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import org.springframework.context.MessageSource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.tthc.officer.nhatky.DongNhatKy;
import vn.tthc.officer.nhatky.ThaoTac;
import vn.tthc.officer.nhatky.NhatKyThaoTacService;
import vn.tthc.officer.hoso.HoSoDtos.HoSoChiTiet;
import vn.tthc.officer.hoso.HoSoDtos.HoSoTomTat;
import vn.tthc.officer.hoso.HoSoDtos.YeuCauQuyetDinh;
import vn.tthc.officer.hoso.HoSoDtos.YeuCauTimKiem;

@RestController
@RequestMapping("/api/ho-so")
public class HoSoController {

    private static final String MOI_TRANG_THAI = "ALL";

    private final TraCuuHoSoService traCuuHoSoService;
    private final XuLyHoSoService xuLyHoSoService;
    private final MessageSource messages;
    private final NhatKyThaoTacService nhatKy;

    public HoSoController(TraCuuHoSoService traCuuHoSoService, XuLyHoSoService xuLyHoSoService, MessageSource messages,
                          NhatKyThaoTacService nhatKy) {
        this.traCuuHoSoService = traCuuHoSoService;
        this.xuLyHoSoService = xuLyHoSoService;
        this.messages = messages;
        this.nhatKy = nhatKy;
    }

    @GetMapping
    public KetQuaTrang<HoSoTomTat> layDanhSach(
            @RequestParam(name = "trangThai", required = false) String trangThaiTho,
            @RequestParam(defaultValue = "") String maThuTuc,
            @RequestParam(name = "trang", required = false) String trangTho,
            @RequestParam(name = "kichThuoc", required = false) String kichThuocTho) {
        return traCuu(trangThaiTho, maThuTuc, "", trangTho, kichThuocTho);
    }

    /** Tìm theo mã hồ sơ, CCCD, họ tên; dùng POST để từ khóa không vào log của máy chủ trung gian. */
    @PostMapping("/tim-kiem")
    public KetQuaTrang<HoSoTomTat> timKiem(@RequestBody(required = false) YeuCauTimKiem yeuCau) {
        var y = yeuCau != null ? yeuCau : new YeuCauTimKiem(null, null, null, null, null);
        return traCuu(y.trangThai(), Objects.toString(y.maThuTuc(), ""), Objects.toString(y.tuKhoa(), ""),
                y.trang(), y.kichThuoc());
    }

    private KetQuaTrang<HoSoTomTat> traCuu(String trangThaiTho, String maThuTuc, String tuKhoa, String trangTho,
                                           String kichThuocTho) {
        Map<String, String> loiTruong = new LinkedHashMap<>();
        TrangThaiHoSo trangThai = MOI_TRANG_THAI.equals(trangThaiTho) ? null
                : Params.layThamSoEnum(trangThaiTho, TrangThaiHoSo.SUBMITTED, TrangThaiHoSo.class,
                        "trangThai", "Trạng thái", loiTruong, messages);
        int trang = Params.layThamSoNguyen(trangTho, 0, 0, Integer.MAX_VALUE, "trang", "Trang", loiTruong, messages);
        int kichThuoc = Params.layThamSoNguyen(kichThuocTho, 20, 1, 100, "kichThuoc", "Số dòng", loiTruong, messages);
        if (!loiTruong.isEmpty()) {
            throw ApiException.duLieuKhongHopLe(loiTruong);
        }
        var ketQua = traCuuHoSoService.layDanhSach(trangThai, maThuTuc.strip(), tuKhoa.strip(), trang, kichThuoc);
        // Không ghi từ khóa: có thể là số CCCD, họ tên.
        nhatKy.ghiSau(DongNhatKy.veHoSo(ThaoTac.APPLICATION_LIST, CurrentUser.layMaNguoiDung(), null,
                tuKhoa.isBlank() ? null : "tuKhoa"));
        return ketQua;
    }

    @GetMapping("/{id}")
    public HoSoChiTiet layChiTiet(@PathVariable String id) {
        var maHoSo = Params.layThamSoUuid(id, "hồ sơ");
        var chiTiet = traCuuHoSoService.layChiTiet(maHoSo);
        // Ghi ở controller: service còn được gọi lại sau khi tiếp nhận, quyết định (F-CM-007 bước 4).
        nhatKy.ghiSau(DongNhatKy.veHoSo(ThaoTac.APPLICATION_VIEW, CurrentUser.layMaNguoiDung(), maHoSo, null));
        return chiTiet;
    }

    @PostMapping("/{id}/tiep-nhan")
    public HoSoChiTiet tiepNhan(@PathVariable String id) {
        return xuLyHoSoService.tiepNhan(Params.layThamSoUuid(id, "hồ sơ"));
    }

    @PostMapping("/{id}/quyet-dinh")
    public HoSoChiTiet raQuyetDinh(@PathVariable String id, @RequestBody(required = false) YeuCauQuyetDinh yeuCau) {
        var maHoSo = Params.layThamSoUuid(id, "hồ sơ");
        String quyetDinh = yeuCau == null || yeuCau.quyetDinh() == null ? "" : yeuCau.quyetDinh();
        String ghiChu = yeuCau == null || yeuCau.ghiChu() == null ? "" : yeuCau.ghiChu().strip();
        Map<String, String> loiTruong = new LinkedHashMap<>();
        String nhanGhiChuBatBuoc = switch (quyetDinh) {
            case "APPROVE" -> null;
            case "REJECT" -> "Lý do từ chối";
            case "REQUEST_SUPPLEMENT" -> "Nội dung yêu cầu bổ sung";
            default -> {
                loiTruong.put("quyetDinh", messages.getMessage("MSG-E008", new Object[] {"quyết định"}, Params.VI));
                yield null;
            }
        };
        if (nhanGhiChuBatBuoc != null && ghiChu.isEmpty()) {
            loiTruong.put("ghiChu", messages.getMessage("MSG-E001", new Object[] {nhanGhiChuBatBuoc}, Params.VI));
        } else if (ghiChu.length() > 1000) {
            // "1000" là chuỗi: MessageFormat in số 1000 thành "1.000".
            loiTruong.put("ghiChu", messages.getMessage("MSG-E007", new Object[] {"Ghi chú / lý do", "1000"}, Params.VI));
        }
        if (!loiTruong.isEmpty()) {
            throw ApiException.duLieuKhongHopLe(loiTruong);
        }
        return xuLyHoSoService.raQuyetDinh(maHoSo, quyetDinh, ghiChu.isEmpty() ? null : ghiChu);
    }

    @GetMapping("/{id}/tep/{idTep}")
    public ResponseEntity<InputStreamResource> taiTep(@PathVariable String id, @PathVariable String idTep) {
        var maHoSo = Params.layThamSoUuid(id, "tệp đính kèm");
        var maTep = Params.layThamSoUuid(idTep, "tệp đính kèm");
        var tep = traCuuHoSoService.taiTep(maHoSo, maTep);
        nhatKy.ghiSau(DongNhatKy.veHoSo(ThaoTac.DOCUMENT_DOWNLOAD, CurrentUser.layMaNguoiDung(), maHoSo, maTep.toString()));
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(tep.loaiTep()))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(tep.tenTep(), StandardCharsets.UTF_8).build().toString())
                .body(new InputStreamResource(tep.noiDung()));
    }
}
