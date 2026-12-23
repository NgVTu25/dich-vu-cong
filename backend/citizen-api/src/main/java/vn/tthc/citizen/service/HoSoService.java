/* Tạo, lưu nháp và xem hồ sơ của người dân đang đăng nhập (F-CIT-004, F-CIT-007). */
package vn.tthc.citizen.service;

import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.MessageSource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import vn.tthc.citizen.domain.HoSo;
import vn.tthc.citizen.domain.LichSuHoSo;
import vn.tthc.citizen.domain.ThuTuc;
import vn.tthc.citizen.domain.TrangThaiHoSo;
import vn.tthc.citizen.repo.HoSoRepository;
import vn.tthc.citizen.repo.LichSuHoSoRepository;
import vn.tthc.citizen.repo.TepHoSoRepository;
import vn.tthc.citizen.repo.ThuTucRepository;
import vn.tthc.citizen.security.CurrentUser;
import vn.tthc.citizen.web.ApiException;
import vn.tthc.citizen.web.HoSoDtos.HoSoChiTiet;
import vn.tthc.citizen.web.HoSoDtos.ThongTinTep;

@Service
public class HoSoService {

    private static final Locale VI = Locale.forLanguageTag("vi");
    private static final Logger log = LoggerFactory.getLogger(HoSoService.class);

    private final HoSoRepository hoSoRepository;
    private final LichSuHoSoRepository lichSuHoSoRepository;
    private final TepHoSoRepository tepHoSoRepository;
    private final ThuTucRepository thuTucRepository;
    private final MessageSource messages;
    private final Clock clock;

    public HoSoService(HoSoRepository hoSoRepository, LichSuHoSoRepository lichSuHoSoRepository,
                       TepHoSoRepository tepHoSoRepository, ThuTucRepository thuTucRepository,
                       MessageSource messages, Clock clock) {
        this.hoSoRepository = hoSoRepository;
        this.lichSuHoSoRepository = lichSuHoSoRepository;
        this.tepHoSoRepository = tepHoSoRepository;
        this.thuTucRepository = thuTucRepository;
        this.messages = messages;
        this.clock = clock;
    }

    @Transactional(timeout = 5)
    public HoSoChiTiet taoNhap(String maThuTuc, JsonNode duLieuToKhai) {
        Map<String, String> fields = new LinkedHashMap<>();
        if (maThuTuc == null || maThuTuc.isBlank()) fields.put("maThuTuc", layThongBao("MSG-E008", "thủ tục"));
        boolean khongCoDuLieu = duLieuToKhai == null || duLieuToKhai.isNull();
        if (!khongCoDuLieu && !duLieuToKhai.isObject()) {
            fields.put("duLieuToKhai", layThongBao("MSG-E002", "Dữ liệu tờ khai"));
        }
        if (!fields.isEmpty()) throw ApiException.duLieuKhongHopLe(fields);

        ThuTuc thuTuc = thuTucRepository.findByMaThuTucAndDangApDungTrue(maThuTuc.trim())
                .orElseThrow(() -> ApiException.tao(HttpStatus.NOT_FOUND, "MSG-E010", "thủ tục"));
        UUID idNguoiDung = CurrentUser.layMaNguoiDung();
        Instant thoiDiem = clock.instant();
        HoSo hoSo = hoSoRepository.save(
                HoSo.taoNhap(thuTuc, idNguoiDung, khongCoDuLieu ? "{}" : duLieuToKhai.toString(), thoiDiem));
        lichSuHoSoRepository.save(LichSuHoSo.tao(hoSo.getId(), idNguoiDung, LichSuHoSo.THAO_TAC_TAO,
                null, TrangThaiHoSo.DRAFT, thoiDiem));
        log.info("application.created id={}", hoSo.getId());
        return taoChiTiet(hoSo);
    }

    @Transactional(timeout = 5)
    public HoSoChiTiet luuNhap(UUID id, JsonNode duLieuToKhai) {
        if (duLieuToKhai == null || duLieuToKhai.isNull() || !duLieuToKhai.isObject()) {
            String maLoi = duLieuToKhai == null || duLieuToKhai.isNull() ? "MSG-E001" : "MSG-E002";
            throw ApiException.duLieuKhongHopLe(Map.of("duLieuToKhai", layThongBao(maLoi, "Dữ liệu tờ khai")));
        }
        HoSo hoSo = khoaHoSoNhap(id);
        hoSo.capNhatToKhai(duLieuToKhai.toString(), CurrentUser.layMaNguoiDung(), clock.instant());
        return taoChiTiet(hoSo);
    }

    @Transactional(readOnly = true, timeout = 5)
    public HoSoChiTiet layChiTiet(UUID id) { return taoChiTiet(timHoSoCuaToi(id)); }

    /** Hồ sơ của người khác trả 404 như không tồn tại. */
    HoSo timHoSoCuaToi(UUID id) {
        return hoSoRepository.findByIdAndIdNguoiNop(id, CurrentUser.layMaNguoiDung()).orElseThrow(this::khongThayHoSo);
    }

    /** Khóa dòng rồi mới kiểm tra trạng thái, để không sửa hồ sơ vừa được nộp ở yêu cầu khác. */
    HoSo khoaHoSoNhap(UUID id) {
        HoSo hoSo = hoSoRepository.timVaKhoa(id, CurrentUser.layMaNguoiDung()).orElseThrow(this::khongThayHoSo);
        kiemTraLaNhap(hoSo);
        return hoSo;
    }

    static void kiemTraLaNhap(HoSo hoSo) {
        if (hoSo.getTrangThai() != TrangThaiHoSo.DRAFT) throw ApiException.tao(HttpStatus.CONFLICT, "MSG-E011");
    }

    private ApiException khongThayHoSo() { return ApiException.tao(HttpStatus.NOT_FOUND, "MSG-E010", "hồ sơ"); }

    private HoSoChiTiet taoChiTiet(HoSo hoSo) {
        var tepDinhKem = tepHoSoRepository.findByIdHoSoOrderByNgayTaiAscIdAsc(hoSo.getId()).stream()
                .map(ThongTinTep::tao).toList();
        return HoSoChiTiet.tao(hoSo, tepDinhKem, lichSuHoSoRepository.layTheoHoSo(hoSo.getId()));
    }

    private String layThongBao(String code, Object... args) { return messages.getMessage(code, args, VI); }
}
