/* Tạo, lưu nháp, nộp, xem và liệt kê hồ sơ của người dân đang đăng nhập (F-CIT-004, F-CIT-006..008). */
package vn.tthc.citizen.hoso;

import vn.tthc.citizen.dancu.DienSanService;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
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
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import vn.tthc.citizen.thutuc.GiayToYeuCau;
import vn.tthc.citizen.thutuc.ThuTuc;
import vn.tthc.citizen.tep.TepHoSoRepository;
import vn.tthc.citizen.thutuc.ThuTucRepository;
import vn.tthc.citizen.xacthuc.CurrentUser;
import vn.tthc.citizen.common.ApiException;
import vn.tthc.citizen.hoso.HoSoDtos.HoSoChiTiet;
import vn.tthc.citizen.hoso.HoSoDtos.HoSoTomTat;
import vn.tthc.citizen.hoso.HoSoDtos.KetQuaTrang;
import vn.tthc.citizen.hoso.HoSoDtos.ThongTinTep;
import vn.tthc.citizen.hoso.HoSoDtos.YeuCauLietKe;

@Service
public class HoSoService {

    static final int SO_KY_TU_TO_KHAI_TOI_DA = 50_000;

    private static final Locale VI = Locale.forLanguageTag("vi");
    private static final int DO_DAI_GHI_CHU_TOI_DA = 1000;
    private static final ZoneId MUI_GIO_VN = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final Logger log = LoggerFactory.getLogger(HoSoService.class);

    private final HoSoRepository hoSoRepository;
    private final LichSuHoSoRepository lichSuHoSoRepository;
    private final TepHoSoRepository tepHoSoRepository;
    private final ThuTucRepository thuTucRepository;
    private final MaHoSoGenerator maHoSoGenerator;
    private final HanGiaiQuyetCalculator hanGiaiQuyetCalculator;
    private final DienSanService dienSanService;
    private final KiemTraToKhai kiemTraToKhai;
    private final ObjectMapper mapper;
    private final MessageSource messages;
    private final Clock clock;

    public HoSoService(HoSoRepository hoSoRepository, LichSuHoSoRepository lichSuHoSoRepository,
                       TepHoSoRepository tepHoSoRepository, ThuTucRepository thuTucRepository,
                       MaHoSoGenerator maHoSoGenerator, HanGiaiQuyetCalculator hanGiaiQuyetCalculator,
                       DienSanService dienSanService, KiemTraToKhai kiemTraToKhai, ObjectMapper mapper,
                       MessageSource messages, Clock clock) {
        this.hoSoRepository = hoSoRepository;
        this.lichSuHoSoRepository = lichSuHoSoRepository;
        this.tepHoSoRepository = tepHoSoRepository;
        this.thuTucRepository = thuTucRepository;
        this.maHoSoGenerator = maHoSoGenerator;
        this.hanGiaiQuyetCalculator = hanGiaiQuyetCalculator;
        this.dienSanService = dienSanService;
        this.kiemTraToKhai = kiemTraToKhai;
        this.mapper = mapper;
        this.messages = messages;
        this.clock = clock;
    }

    @Transactional(timeout = 5)
    public HoSoChiTiet taoNhap(String maThuTuc, JsonNode duLieuToKhai, Integer phienBanBieuMau) {
        Map<String, String> fields = new LinkedHashMap<>();
        if (maThuTuc == null || maThuTuc.isBlank()) fields.put("maThuTuc", layThongBao("MSG-E008", "thủ tục"));
        boolean khongCoDuLieu = duLieuToKhai == null || duLieuToKhai.isNull();
        if (!khongCoDuLieu && !duLieuToKhai.isObject()) {
            fields.put("duLieuToKhai", layThongBao("MSG-E002", "Dữ liệu tờ khai"));
        }
        if (!fields.isEmpty()) throw ApiException.duLieuKhongHopLe(fields);

        ThuTuc thuTuc = thuTucRepository.findByMaThuTucAndDangApDungTrue(maThuTuc.trim())
                .orElseThrow(this::khongThayThuTuc);
        // Người dân có thể đã mở trang kê khai trước khi phiên bản mới được kích hoạt (QA-59).
        if (phienBanBieuMau != null && !thuTucRepository.coPhienBanDaApDung(thuTuc.getId(), phienBanBieuMau)) {
            throw ApiException.duLieuKhongHopLe(Map.of("phienBanBieuMau", layThongBao("MSG-E002", "Phiên bản biểu mẫu")));
        }
        UUID idNguoiDung = CurrentUser.layMaNguoiDung();
        // Mỗi người một nháp cho mỗi thủ tục; khóa đến hết giao dịch để hai request đồng thời không cùng tạo được.
        hoSoRepository.khoaTaoNhap(idNguoiDung + ":" + thuTuc.getId());
        if (hoSoRepository.existsByIdNguoiNopAndThuTucAndTrangThai(idNguoiDung, thuTuc, TrangThaiHoSo.DRAFT)) {
            throw ApiException.tao(HttpStatus.CONFLICT, "MSG-E038");
        }
        Instant thoiDiem = clock.instant();
        if (!khongCoDuLieu) chanToKhaiQuaLon(duLieuToKhai);
        int phienBan = phienBanBieuMau == null ? thuTuc.getPhienBan() : phienBanBieuMau;
        String toKhai = khoaToKhai(thuTuc, phienBan, khongCoDuLieu ? "{}" : duLieuToKhai.toString(), idNguoiDung, true);
        HoSo hoSo = hoSoRepository.save(HoSo.taoNhap(thuTuc, phienBan, idNguoiDung, toKhai, thoiDiem));
        lichSuHoSoRepository.save(LichSuHoSo.tao(hoSo.getId(), idNguoiDung, LichSuHoSo.THAO_TAC_TAO,
                null, TrangThaiHoSo.DRAFT, null, thoiDiem));
        log.info("application.created id={}", hoSo.getId());
        return taoChiTiet(hoSo);
    }

    @Transactional(timeout = 5)
    public HoSoChiTiet luuNhap(UUID id, JsonNode duLieuToKhai) {
        if (duLieuToKhai == null || duLieuToKhai.isNull() || !duLieuToKhai.isObject()) {
            String maLoi = duLieuToKhai == null || duLieuToKhai.isNull() ? "MSG-E001" : "MSG-E002";
            throw ApiException.duLieuKhongHopLe(Map.of("duLieuToKhai", layThongBao(maLoi, "Dữ liệu tờ khai")));
        }
        HoSo hoSo = khoaHoSoDuocSua(id);
        UUID idNguoiDung = CurrentUser.layMaNguoiDung();
        chanToKhaiQuaLon(duLieuToKhai);
        hoSo.capNhatToKhai(khoaToKhai(hoSo.getThuTuc(), hoSo.getPhienBanBieuMau(), duLieuToKhai.toString(), idNguoiDung, false),
                idNguoiDung, clock.instant());
        return taoChiTiet(hoSo);
    }

    @Transactional(timeout = 5)
    public HoSoChiTiet nop(UUID id) {
        HoSo hoSo = khoaHoSo(id);
        kiemTraTrangThai(hoSo.getTrangThai() == TrangThaiHoSo.DRAFT);
        if (!hoSo.getThuTuc().isDangApDung()) throw khongThayThuTuc();
        kiemTraDuGiayTo(hoSo, tepHoSoRepository.layMaGiayToDaDinhKem(id));

        UUID idNguoiDung = CurrentUser.layMaNguoiDung();
        Instant thoiDiem = clock.instant();
        LocalDate ngayNop = LocalDate.ofInstant(thoiDiem, MUI_GIO_VN);
        khoaToKhaiTruocKhiNop(hoSo, idNguoiDung, thoiDiem);
        kiemTraToKhai(hoSo);
        hoSo.nop(maHoSoGenerator.sinhMa(ngayNop, idNguoiDung),
                hanGiaiQuyetCalculator.tinhHan(ngayNop, hoSo.getThuTuc().getSoNgayXuLy()), idNguoiDung, thoiDiem);
        lichSuHoSoRepository.save(LichSuHoSo.tao(id, idNguoiDung, LichSuHoSo.THAO_TAC_NOP,
                TrangThaiHoSo.DRAFT, TrangThaiHoSo.SUBMITTED, null, thoiDiem));
        log.info("application.submitted id={} code={}", id, hoSo.getMaHoSo());
        return taoChiTiet(hoSo);
    }

    /** Khác nop(): giữ mã hồ sơ, và vẫn nhận khi thủ tục đã ngừng áp dụng vì hồ sơ đã được tiếp nhận từ trước. */
    @Transactional(timeout = 5)
    public HoSoChiTiet nopBoSung(UUID id, String ghiChu) {
        String ghiChuDaCat = chuanHoaGhiChu(ghiChu);
        HoSo hoSo = khoaHoSo(id);
        kiemTraTrangThai(hoSo.getTrangThai() == TrangThaiHoSo.NEED_SUPPLEMENT);
        kiemTraDuGiayTo(hoSo, tepHoSoRepository.layMaGiayToDaDinhKem(id));

        UUID idNguoiDung = CurrentUser.layMaNguoiDung();
        Instant thoiDiem = clock.instant();
        khoaToKhaiTruocKhiNop(hoSo, idNguoiDung, thoiDiem);
        kiemTraToKhai(hoSo);
        hoSo.nopBoSung(hanGiaiQuyetCalculator.tinhHan(LocalDate.ofInstant(thoiDiem, MUI_GIO_VN),
                hoSo.getThuTuc().getSoNgayXuLy()), idNguoiDung, thoiDiem);
        lichSuHoSoRepository.save(LichSuHoSo.tao(id, idNguoiDung, LichSuHoSo.THAO_TAC_NOP_BO_SUNG,
                TrangThaiHoSo.NEED_SUPPLEMENT, TrangThaiHoSo.SUBMITTED, ghiChuDaCat, thoiDiem));
        log.info("application.resubmitted id={}", id);
        return taoChiTiet(hoSo);
    }

    String chuanHoaGhiChu(String ghiChu) {
        String ghiChuDaCat = ghiChu == null || ghiChu.isBlank() ? null : ghiChu.trim();
        if (ghiChuDaCat != null && ghiChuDaCat.length() > DO_DAI_GHI_CHU_TOI_DA) {
            throw ApiException.duLieuKhongHopLe(Map.of("ghiChu",
                    layThongBao("MSG-E007", "Ghi chú phản hồi", String.valueOf(DO_DAI_GHI_CHU_TOI_DA))));
        }
        return ghiChuDaCat;
    }

    /** Chỉ hồ sơ của người đang đăng nhập; tham số null là không lọc. */
    @Transactional(readOnly = true, timeout = 5)
    public KetQuaTrang<HoSoTomTat> layDanhSachCuaToi(YeuCauLietKe yeuCau) {
        return KetQuaTrang.tao(hoSoRepository.layDanhSach(CurrentUser.layMaNguoiDung(), yeuCau.getTrangThai(),
                yeuCau.getMaThuTuc(), yeuCau.getMaHoSo(), PageRequest.of(yeuCau.getTrang(), yeuCau.getKichThuoc())));
    }

    @Transactional(readOnly = true, timeout = 5)
    public HoSoChiTiet layChiTiet(UUID id) { return taoChiTiet(timHoSoCuaToi(id)); }

    /** Hồ sơ của người khác trả 404 như không tồn tại. */
    public HoSo timHoSoCuaToi(UUID id) {
        return hoSoRepository.findByIdAndIdNguoiNop(id, CurrentUser.layMaNguoiDung()).orElseThrow(this::khongThayHoSo);
    }

    /** Khóa dòng rồi mới kiểm tra trạng thái, để không sửa hồ sơ vừa được nộp ở yêu cầu khác. */
    private HoSo khoaHoSo(UUID id) {
        return hoSoRepository.timVaKhoa(id, CurrentUser.layMaNguoiDung()).orElseThrow(this::khongThayHoSo);
    }

    public HoSo khoaHoSoDuocSua(UUID id) {
        HoSo hoSo = khoaHoSo(id);
        kiemTraDuocSua(hoSo);
        return hoSo;
    }

    public static void kiemTraDuocSua(HoSo hoSo) { kiemTraTrangThai(hoSo.duocSua()); }

    private static void kiemTraTrangThai(boolean hopLe) {
        if (!hopLe) throw ApiException.tao(HttpStatus.CONFLICT, "MSG-E011");
    }

    /** Dữ liệu dân cư có thể đã đổi sau lần lưu cuối. */
    private void khoaToKhaiTruocKhiNop(HoSo hoSo, UUID idNguoiDung, Instant thoiDiem) {
        hoSo.capNhatToKhai(khoaToKhai(hoSo.getThuTuc(), hoSo.getPhienBanBieuMau(), hoSo.getDuLieuToKhai(), idNguoiDung, false),
                idNguoiDung, thoiDiem);
    }

    /** Ghi mặc định vào ô khóa trước, để dữ liệu dân cư điền sẵn vẫn thắng nếu cùng ô. */
    String khoaToKhai(ThuTuc thuTuc, int phienBan, String duLieuToKhai, UUID idNguoiDung, boolean taoMoi) {
        String bieuMau = thuTucRepository.layBieuMau(thuTuc.getId(), phienBan);
        return dienSanService.khoaTruong(thuTuc, kiemTraToKhai.ghiMacDinhOKhoa(bieuMau, duLieuToKhai), idNguoiDung, taoMoi);
    }

    /** Nháp không kiểm tra từng ô, nên phải chặn kích thước ngay khi lưu. */
    void chanToKhaiQuaLon(JsonNode duLieuToKhai) {
        if (duLieuToKhai.toString().length() > SO_KY_TU_TO_KHAI_TOI_DA) {
            throw ApiException.duLieuKhongHopLe(Map.of("duLieuToKhai",
                    layThongBao("MSG-E007", "Dữ liệu tờ khai", String.valueOf(SO_KY_TU_TO_KHAI_TOI_DA))));
        }
    }

    /** Kiểm tra sau khi ghi đè ô khóa, theo đúng phiên bản biểu mẫu của hồ sơ; có lỗi thì giao dịch hoàn tác. */
    void kiemTraToKhai(HoSo hoSo) {
        Map<String, String> loi = kiemTraToKhai.kiemTra(
                thuTucRepository.layBieuMau(hoSo.getThuTuc().getId(), hoSo.getPhienBanBieuMau()), hoSo.getDuLieuToKhai());
        if (!loi.isEmpty()) {
            log.info("application.submit.invalidForm id={} count={}", hoSo.getId(), loi.size());
            throw ApiException.duLieuKhongHopLe(loi);
        }
    }

    void kiemTraDuGiayTo(HoSo hoSo, Set<String> daDinhKem) {
        Map<String, String> giayToThieu = new LinkedHashMap<>();
        for (GiayToYeuCau giayTo : docGiayToYeuCau(hoSo.getThuTuc())) {
            if (giayTo.batBuoc() && !daDinhKem.contains(giayTo.maGiayTo())) {
                giayToThieu.put(giayTo.maGiayTo(), layThongBao("MSG-E016", giayTo.tenGiayTo()));
            }
        }
        if (!giayToThieu.isEmpty()) {
            log.info("application.submit.missingDocs id={} count={}", hoSo.getId(), giayToThieu.size());
            throw ApiException.taoKemLoiTruong(HttpStatus.BAD_REQUEST, "MSG-E015", giayToThieu);
        }
    }

    public List<GiayToYeuCau> docGiayToYeuCau(ThuTuc thuTuc) {
        return List.of(mapper.readValue(thuTuc.getGiayToYeuCau(), GiayToYeuCau[].class));
    }

    ApiException khongThayThuTuc() { return ApiException.tao(HttpStatus.NOT_FOUND, "MSG-E010", "thủ tục"); }

    ApiException khongThayHoSo() { return ApiException.tao(HttpStatus.NOT_FOUND, "MSG-E010", "hồ sơ"); }

    private HoSoChiTiet taoChiTiet(HoSo hoSo) {
        var tepDinhKem = tepHoSoRepository.findByIdHoSoOrderByNgayTaiAscIdAsc(hoSo.getId()).stream()
                .map(ThongTinTep::tao).toList();
        return HoSoChiTiet.tao(hoSo, thuTucRepository.layBieuMau(hoSo.getThuTuc().getId(), hoSo.getPhienBanBieuMau()), tepDinhKem, lichSuHoSoRepository.layTheoHoSo(hoSo.getId()));
    }

    private String layThongBao(String code, Object... args) { return messages.getMessage(code, args, VI); }
}
