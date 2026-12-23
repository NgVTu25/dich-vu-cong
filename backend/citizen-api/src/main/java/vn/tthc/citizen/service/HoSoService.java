/* Tạo, lưu nháp, nộp, xem và liệt kê hồ sơ của người dân đang đăng nhập (F-CIT-004, F-CIT-006, F-CIT-007). */
package vn.tthc.citizen.service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.MessageSource;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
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
import vn.tthc.citizen.web.HoSoDtos.HoSoTomTat;
import vn.tthc.citizen.web.HoSoDtos.KetQuaTrang;
import vn.tthc.citizen.web.HoSoDtos.ThongTinTep;

@Service
public class HoSoService {

    private static final Locale VI = Locale.forLanguageTag("vi");
    private static final ZoneId MUI_GIO_VN = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final Logger log = LoggerFactory.getLogger(HoSoService.class);

    private final HoSoRepository hoSoRepository;
    private final LichSuHoSoRepository lichSuHoSoRepository;
    private final TepHoSoRepository tepHoSoRepository;
    private final ThuTucRepository thuTucRepository;
    private final MaHoSoGenerator maHoSoGenerator;
    private final HanGiaiQuyetCalculator hanGiaiQuyetCalculator;
    private final ObjectMapper mapper;
    private final MessageSource messages;
    private final Clock clock;

    public HoSoService(HoSoRepository hoSoRepository, LichSuHoSoRepository lichSuHoSoRepository,
                       TepHoSoRepository tepHoSoRepository, ThuTucRepository thuTucRepository,
                       MaHoSoGenerator maHoSoGenerator, HanGiaiQuyetCalculator hanGiaiQuyetCalculator,
                       ObjectMapper mapper, MessageSource messages, Clock clock) {
        this.hoSoRepository = hoSoRepository;
        this.lichSuHoSoRepository = lichSuHoSoRepository;
        this.tepHoSoRepository = tepHoSoRepository;
        this.thuTucRepository = thuTucRepository;
        this.maHoSoGenerator = maHoSoGenerator;
        this.hanGiaiQuyetCalculator = hanGiaiQuyetCalculator;
        this.mapper = mapper;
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

    @Transactional(timeout = 5)
    public HoSoChiTiet nop(UUID id) {
        HoSo hoSo = khoaHoSoNhap(id);
        kiemTraDuGiayTo(hoSo);

        UUID idNguoiDung = CurrentUser.layMaNguoiDung();
        Instant thoiDiem = clock.instant();
        LocalDate ngayNop = LocalDate.ofInstant(thoiDiem, MUI_GIO_VN);
        hoSo.nop(maHoSoGenerator.sinhMa(ngayNop, idNguoiDung),
                hanGiaiQuyetCalculator.tinhHan(ngayNop, hoSo.getThuTuc().getSoNgayXuLy()), idNguoiDung, thoiDiem);
        lichSuHoSoRepository.save(LichSuHoSo.tao(id, idNguoiDung, LichSuHoSo.THAO_TAC_NOP,
                TrangThaiHoSo.DRAFT, TrangThaiHoSo.SUBMITTED, thoiDiem));
        log.info("application.submitted id={} code={}", id, hoSo.getMaHoSo());
        return taoChiTiet(hoSo);
    }

    /** Chỉ hồ sơ của người đang đăng nhập; tham số null là không lọc. */
    @Transactional(readOnly = true, timeout = 5)
    public KetQuaTrang<HoSoTomTat> layDanhSachCuaToi(TrangThaiHoSo trangThai, String maThuTuc, String maHoSo,
                                                     int trang, int kichThuoc) {
        UUID idNguoiDung = CurrentUser.layMaNguoiDung();
        List<Specification<HoSo>> dieuKien = new ArrayList<>();
        dieuKien.add((h, q, cb) -> cb.equal(h.get("idNguoiNop"), idNguoiDung));
        if (trangThai != null) dieuKien.add((h, q, cb) -> cb.equal(h.get("trangThai"), trangThai));
        if (maThuTuc != null) dieuKien.add((h, q, cb) -> cb.equal(h.get("thuTuc").get("maThuTuc"), maThuTuc));
        if (maHoSo != null) dieuKien.add((h, q, cb) -> cb.equal(h.get("maHoSo"), maHoSo));
        var thuTuSapXep = Sort.by(Sort.Order.desc("ngayTao"), Sort.Order.asc("id"));
        return KetQuaTrang.tao(hoSoRepository.findAll(Specification.allOf(dieuKien),
                PageRequest.of(trang, kichThuoc, thuTuSapXep)).map(HoSoTomTat::tao));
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

    private void kiemTraDuGiayTo(HoSo hoSo) {
        Set<String> daDinhKem = tepHoSoRepository.layMaGiayToDaDinhKem(hoSo.getId());
        Map<String, String> giayToThieu = new LinkedHashMap<>();
        for (JsonNode giayTo : mapper.readTree(hoSo.getThuTuc().getGiayToYeuCau())) {
            String maGiayTo = giayTo.path("maGiayTo").asString();
            if (giayTo.path("batBuoc").asBoolean() && !daDinhKem.contains(maGiayTo)) {
                giayToThieu.put(maGiayTo, layThongBao("MSG-E016", giayTo.path("tenGiayTo").asString()));
            }
        }
        if (!giayToThieu.isEmpty()) {
            log.info("application.submit.missingDocs id={} count={}", hoSo.getId(), giayToThieu.size());
            throw ApiException.taoKemLoiTruong(HttpStatus.BAD_REQUEST, "MSG-E015", giayToThieu);
        }
    }

    private ApiException khongThayHoSo() { return ApiException.tao(HttpStatus.NOT_FOUND, "MSG-E010", "hồ sơ"); }

    private HoSoChiTiet taoChiTiet(HoSo hoSo) {
        var tepDinhKem = tepHoSoRepository.findByIdHoSoOrderByNgayTaiAscIdAsc(hoSo.getId()).stream()
                .map(ThongTinTep::tao).toList();
        return HoSoChiTiet.tao(hoSo, tepDinhKem, lichSuHoSoRepository.layTheoHoSo(hoSo.getId()));
    }

    private String layThongBao(String code, Object... args) { return messages.getMessage(code, args, VI); }
}
