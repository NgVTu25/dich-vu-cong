/*
 * Nộp và nộp bổ sung gửi một lần: tờ khai và tệp trong một request (F-CIT-006, F-CIT-008). Kiểm tra hết rồi mới ghi tệp lên kho,
 * sau đó tạo hoặc chuyển hồ sơ sang SUBMITTED trong một transaction. Gửi lại cùng ID không tạo hồ sơ trùng.
 */
package vn.tthc.citizen.hoso;

import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.MultiValueMap;
import org.springframework.web.multipart.MultipartFile;
import vn.tthc.citizen.common.ApiException;
import vn.tthc.citizen.common.LuuTruS3Exception;
import tools.jackson.databind.JsonNode;
import vn.tthc.citizen.hoso.HoSoDtos.HoSoChiTiet;
import vn.tthc.citizen.hoso.HoSoDtos.YeuCauNopBoSung;
import vn.tthc.citizen.hoso.HoSoDtos.YeuCauTaoHoSo;
import vn.tthc.citizen.tep.KiemTraTep;
import vn.tthc.citizen.tep.KiemTraTep.TepDaKiemTra;
import vn.tthc.citizen.tep.LuuTruS3Service;
import vn.tthc.citizen.tep.TepHoSo;
import vn.tthc.citizen.tep.TepHoSoRepository;
import vn.tthc.citizen.tep.TepHoSoService;
import vn.tthc.citizen.thutuc.GiayToYeuCau;
import vn.tthc.citizen.thutuc.ThuTuc;
import vn.tthc.citizen.thutuc.ThuTucRepository;
import vn.tthc.citizen.xacthuc.CurrentUser;

@Service
public class NopHoSoService {

    private static final long TONG_DUNG_LUONG_TOI_DA = 25L * 1024 * 1024;
    private static final ZoneId MUI_GIO_VN = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final Logger log = LoggerFactory.getLogger(NopHoSoService.class);

    private final HoSoService hoSoService;
    private final HoSoRepository hoSoRepository;
    private final LichSuHoSoRepository lichSuHoSoRepository;
    private final TepHoSoRepository tepHoSoRepository;
    private final TepHoSoService tepHoSoService;
    private final ThuTucRepository thuTucRepository;
    private final LuuTruS3Service luuTruS3Service;
    private final MaHoSoGenerator maHoSoGenerator;
    private final HanGiaiQuyetCalculator hanGiaiQuyetCalculator;
    private final TransactionTemplate giaoDich;
    private final Clock clock;

    public NopHoSoService(HoSoService hoSoService, HoSoRepository hoSoRepository,
                          LichSuHoSoRepository lichSuHoSoRepository, TepHoSoRepository tepHoSoRepository,
                          TepHoSoService tepHoSoService, ThuTucRepository thuTucRepository,
                          LuuTruS3Service luuTruS3Service, MaHoSoGenerator maHoSoGenerator,
                          HanGiaiQuyetCalculator hanGiaiQuyetCalculator, PlatformTransactionManager quanLyGiaoDich,
                          Clock clock) {
        this.hoSoService = hoSoService;
        this.hoSoRepository = hoSoRepository;
        this.lichSuHoSoRepository = lichSuHoSoRepository;
        this.tepHoSoRepository = tepHoSoRepository;
        this.tepHoSoService = tepHoSoService;
        this.thuTucRepository = thuTucRepository;
        this.luuTruS3Service = luuTruS3Service;
        this.maHoSoGenerator = maHoSoGenerator;
        this.hanGiaiQuyetCalculator = hanGiaiQuyetCalculator;
        this.giaoDich = new TransactionTemplate(quanLyGiaoDich);
        this.giaoDich.setTimeout(5);
        this.clock = clock;
    }

    /**
     * Hồ sơ sẽ nộp: bản chưa lưu mang tờ khai đã khóa ô, mã giấy tờ của các tệp đang tính vào giới hạn lượt này,
     * và của mọi tệp sẽ còn trên hồ sơ.
     */
    private record ChuanBi(boolean laNhap, HoSo banTam, List<GiayToYeuCau> giayToYeuCau, List<String> maGiayToLuotNay,
                           List<String> maGiayToDaCo) {}

    public HoSoChiTiet nop(UUID id, YeuCauTaoHoSo yeuCau, MultiValueMap<String, MultipartFile> cacTep) throws IOException {
        kiemTraYeuCau(yeuCau, cacTep);
        UUID idNguoiDung = CurrentUser.layMaNguoiDung();
        ChuanBi chuanBi = giaoDich.execute(t -> chuanBi(id, yeuCau, idNguoiDung));
        if (chuanBi == null) return hoSoService.layChiTiet(id);
        kiemTraCacTep(chuanBi, cacTep);
        hoSoService.kiemTraToKhai(chuanBi.banTam());

        List<TepHoSo> daGhi = new ArrayList<>();
        try {
            ghiLenKho(id, chuanBi, cacTep, idNguoiDung, daGhi);
            if (!giaoDich.execute(t -> ghiHoSo(id, chuanBi, daGhi, idNguoiDung))) {
                daGhi.forEach(tepHoSoService::xoaTrenKho);
            }
        } catch (IOException | RuntimeException e) {
            xoaTepVuaGhi(id, daGhi, e);
            throw e;
        }
        return hoSoService.layChiTiet(id);
    }

    /** Tờ khai và tệp mới trong một request; tệp người dân bỏ chỉ xóa trên kho sau khi commit. */
    public HoSoChiTiet nopBoSung(UUID id, YeuCauNopBoSung yeuCau, MultiValueMap<String, MultipartFile> cacTep)
            throws IOException {
        if (yeuCau == null) throw ApiException.tao(HttpStatus.BAD_REQUEST, "MSG-E006");
        String ghiChu = hoSoService.chuanHoaGhiChu(yeuCau.ghiChu());
        kiemTraKhoiLuong(yeuCau.duLieuToKhai(), cacTep);
        Set<UUID> xoaTep = yeuCau.xoaTep() == null ? Set.of() : new HashSet<>(yeuCau.xoaTep());
        UUID idNguoiDung = CurrentUser.layMaNguoiDung();
        ChuanBi chuanBi = giaoDich.execute(t -> chuanBiBoSung(id, yeuCau, xoaTep, idNguoiDung));
        kiemTraCacTep(chuanBi, cacTep);
        hoSoService.kiemTraToKhai(chuanBi.banTam());

        List<TepHoSo> daGhi = new ArrayList<>();
        List<TepHoSo> daBo;
        try {
            ghiLenKho(id, chuanBi, cacTep, idNguoiDung, daGhi);
            daBo = giaoDich.execute(t -> ghiBoSung(id, chuanBi, daGhi, xoaTep, ghiChu, idNguoiDung));
        } catch (IOException | RuntimeException e) {
            xoaTepVuaGhi(id, daGhi, e);
            throw e;
        }
        daBo.forEach(tepHoSoService::xoaTrenKho);
        return hoSoService.layChiTiet(id);
    }

    private ChuanBi chuanBiBoSung(UUID id, YeuCauNopBoSung yeuCau, Set<UUID> xoaTep, UUID idNguoiDung) {
        HoSo hoSo = hoSoService.timHoSoCuaToi(id);
        kiemTraCanBoSung(hoSo);
        List<TepHoSo> daCo = tepHoSoRepository.findByIdHoSoOrderByNgayTaiAscIdAsc(id);
        timTepBo(hoSo, daCo, xoaTep);
        List<TepHoSo> giuLai = daCo.stream().filter(tep -> !xoaTep.contains(tep.getId())).toList();
        ThuTuc thuTuc = hoSo.getThuTuc();
        String toKhai = hoSoService.khoaToKhai(thuTuc, hoSo.getPhienBanBieuMau(), yeuCau.duLieuToKhai().toString(),
                idNguoiDung, false);
        return new ChuanBi(false,
                HoSo.taoNhap(id, thuTuc, hoSo.getPhienBanBieuMau(), idNguoiDung, toKhai, clock.instant()),
                hoSoService.docGiayToYeuCau(thuTuc),
                giuLai.stream().filter(tep -> !hoSo.daNopTep(tep)).map(TepHoSo::getMaGiayTo).toList(),
                giuLai.stream().map(TepHoSo::getMaGiayTo).toList());
    }

    private List<TepHoSo> ghiBoSung(UUID id, ChuanBi chuanBi, List<TepHoSo> cacTep, Set<UUID> xoaTep, String ghiChu,
                                    UUID idNguoiDung) {
        HoSo hoSo = hoSoRepository.timVaKhoa(id, idNguoiDung).orElseThrow(hoSoService::khongThayHoSo);
        kiemTraCanBoSung(hoSo);
        Instant thoiDiem = clock.instant();
        List<TepHoSo> daBo = timTepBo(hoSo, tepHoSoRepository.findByIdHoSoOrderByNgayTaiAscIdAsc(id), xoaTep);
        tepHoSoRepository.deleteAll(daBo);
        // Kiểm tra trước khi nộp: nopBoSung đổi NGAY_NOP, mốc dùng để đếm tệp của lượt này.
        luuTep(id, cacTep);
        hoSoService.kiemTraDuGiayTo(hoSo, tepHoSoRepository.layMaGiayToDaDinhKem(id));
        hoSo.capNhatToKhai(chuanBi.banTam().getDuLieuToKhai(), idNguoiDung, thoiDiem);
        hoSo.nopBoSung(hanGiaiQuyetCalculator.tinhHan(LocalDate.ofInstant(thoiDiem, MUI_GIO_VN),
                hoSo.getThuTuc().getSoNgayXuLy()), idNguoiDung, thoiDiem);
        lichSuHoSoRepository.save(LichSuHoSo.tao(id, idNguoiDung, LichSuHoSo.THAO_TAC_NOP_BO_SUNG,
                TrangThaiHoSo.NEED_SUPPLEMENT, TrangThaiHoSo.SUBMITTED, ghiChu, thoiDiem));
        log.info("application.resubmitted id={}", id);
        return daBo;
    }

    private void kiemTraCanBoSung(HoSo hoSo) {
        if (hoSo.getTrangThai() != TrangThaiHoSo.NEED_SUPPLEMENT) throw ApiException.tao(HttpStatus.CONFLICT, "MSG-E011");
    }

    /** Chỉ bỏ được tệp của hồ sơ này và của lượt này; tệp đã nộp cán bộ đã xem. */
    private List<TepHoSo> timTepBo(HoSo hoSo, List<TepHoSo> daCo, Set<UUID> xoaTep) {
        List<TepHoSo> daBo = daCo.stream().filter(tep -> xoaTep.contains(tep.getId())).toList();
        if (daBo.size() != xoaTep.size()) throw ApiException.tao(HttpStatus.NOT_FOUND, "MSG-E010", "tệp đính kèm");
        if (daBo.stream().anyMatch(hoSo::daNopTep)) throw ApiException.tao(HttpStatus.CONFLICT, "MSG-E011");
        return daBo;
    }

    private void ghiLenKho(UUID id, ChuanBi chuanBi, MultiValueMap<String, MultipartFile> cacTep, UUID idNguoiDung,
                           List<TepHoSo> daGhi) throws IOException {
        Instant thoiDiem = clock.instant();
        for (Map.Entry<String, List<MultipartFile>> muc : cacTep.entrySet()) {
            GiayToYeuCau giayTo = timGiayTo(chuanBi, muc.getKey());
            for (MultipartFile tepGui : muc.getValue()) {
                // Đọc lại từng tệp ở đây để không giữ cả 25 MB trong bộ nhớ.
                TepDaKiemTra daKiemTra = KiemTraTep.kiemTra(giayTo, tepGui);
                TepHoSo tep = TepHoSo.tao(id, giayTo.maGiayTo(), daKiemTra.tenTep(), daKiemTra.loaiTep(),
                        daKiemTra.duoiTep(), daKiemTra.noiDung().length, idNguoiDung, thoiDiem);
                // Ghi nhận trước: kho có thể đã lưu rồi mới quá thời gian chờ, mà job dọn bỏ qua hồ sơ chưa tồn tại.
                daGhi.add(tep);
                luuTruS3Service.ghi(tep.getKhoaLuuTru(), daKiemTra.noiDung(), tep.getLoaiTep());
            }
        }
    }

    private void xoaTepVuaGhi(UUID id, List<TepHoSo> daGhi, Exception e) {
        // Chỉ xóa khi chắc chắn chưa commit; lỗi CSDL lúc commit trên hồ sơ có thật thì để DonTepMoCoiJob dọn.
        if (e instanceof ApiException || e instanceof LuuTruS3Exception || e instanceof IOException
                || !hoSoRepository.existsById(id)) {
            daGhi.forEach(tepHoSoService::xoaTrenKho);
        }
    }

    private void luuTep(UUID id, List<TepHoSo> cacTep) {
        tepHoSoRepository.saveAll(cacTep);
        // Đếm lại sau khi khóa: tab khác có thể vừa thêm hoặc xóa tệp.
        for (TepHoSo tep : cacTep) {
            if (tepHoSoRepository.demTepLuotNay(id, tep.getMaGiayTo()) > TepHoSoService.SO_TEP_TOI_DA) throw quaSoTep();
        }
    }

    private void kiemTraYeuCau(YeuCauTaoHoSo yeuCau, MultiValueMap<String, MultipartFile> cacTep) {
        if (yeuCau == null || yeuCau.maThuTuc() == null) throw ApiException.tao(HttpStatus.BAD_REQUEST, "MSG-E006");
        kiemTraKhoiLuong(yeuCau.duLieuToKhai(), cacTep);
    }

    private void kiemTraKhoiLuong(JsonNode duLieuToKhai, MultiValueMap<String, MultipartFile> cacTep) {
        if (duLieuToKhai == null || !duLieuToKhai.isObject()) throw ApiException.tao(HttpStatus.BAD_REQUEST, "MSG-E006");
        hoSoService.chanToKhaiQuaLon(duLieuToKhai);
        long tong = cacTep.values().stream().flatMap(List::stream).mapToLong(MultipartFile::getSize).sum();
        if (tong > TONG_DUNG_LUONG_TOI_DA) throw ApiException.tao(HttpStatus.BAD_REQUEST, "MSG-E052", "25 MB");
    }

    /** Trả null khi hồ sơ của mình đã nộp: request này là gửi lại. */
    private ChuanBi chuanBi(UUID id, YeuCauTaoHoSo yeuCau, UUID idNguoiDung) {
        HoSo nhap = hoSoRepository.findById(id).orElse(null);
        if (nhap != null && hoSoRepository.findByIdAndIdNguoiNop(id, idNguoiDung).isEmpty()) {
            throw hoSoService.khongThayHoSo();
        }
        if (nhap != null && nhap.getTrangThai() != TrangThaiHoSo.DRAFT) return null;
        // Nháp đã xóa: không cho tab còn mở dựng lại nó.
        if (nhap == null && hoSoRepository.daTungCo(id)) throw hoSoService.khongThayHoSo();

        ThuTuc thuTuc;
        int phienBan;
        if (nhap == null) {
            thuTuc = thuTucRepository.findByMaThuTucAndDangApDungTrue(yeuCau.maThuTuc().trim())
                    .orElseThrow(hoSoService::khongThayThuTuc);
            phienBan = yeuCau.phienBanBieuMau() == null ? thuTuc.getPhienBan() : yeuCau.phienBanBieuMau();
            if (yeuCau.phienBanBieuMau() != null && !thuTucRepository.coPhienBanDaApDung(thuTuc.getId(), phienBan)) {
                throw ApiException.tao(HttpStatus.BAD_REQUEST, "MSG-E006");
            }
        } else {
            thuTuc = nhap.getThuTuc();
            if (!thuTuc.getMaThuTuc().equals(yeuCau.maThuTuc().trim())) {
                throw ApiException.tao(HttpStatus.BAD_REQUEST, "MSG-E006");
            }
            if (!thuTuc.isDangApDung()) throw hoSoService.khongThayThuTuc();
            phienBan = nhap.getPhienBanBieuMau();
        }
        String toKhai = hoSoService.khoaToKhai(thuTuc, phienBan, yeuCau.duLieuToKhai().toString(), idNguoiDung, nhap == null);
        List<String> maGiayToDaCo = tepHoSoRepository.findByIdHoSoOrderByNgayTaiAscIdAsc(id).stream()
                .map(TepHoSo::getMaGiayTo).toList();
        return new ChuanBi(nhap != null, HoSo.taoNhap(id, thuTuc, phienBan, idNguoiDung, toKhai, clock.instant()),
                hoSoService.docGiayToYeuCau(thuTuc), maGiayToDaCo, maGiayToDaCo);
    }

    private void kiemTraCacTep(ChuanBi chuanBi, MultiValueMap<String, MultipartFile> cacTep) throws IOException {
        for (Map.Entry<String, List<MultipartFile>> muc : cacTep.entrySet()) {
            GiayToYeuCau giayTo = timGiayTo(chuanBi, muc.getKey());
            long daCo = chuanBi.maGiayToLuotNay().stream().filter(muc.getKey()::equals).count();
            if (daCo + muc.getValue().size() > TepHoSoService.SO_TEP_TOI_DA) throw quaSoTep();
            for (MultipartFile tepGui : muc.getValue()) KiemTraTep.kiemTra(giayTo, tepGui);
        }
        Set<String> daDinhKem = new HashSet<>(chuanBi.maGiayToDaCo());
        daDinhKem.addAll(cacTep.keySet());
        hoSoService.kiemTraDuGiayTo(chuanBi.banTam(), daDinhKem);
    }

    private GiayToYeuCau timGiayTo(ChuanBi chuanBi, String maGiayTo) {
        return chuanBi.giayToYeuCau().stream().filter(g -> g.maGiayTo().equals(maGiayTo))
                .findFirst().orElseThrow(() -> ApiException.tao(HttpStatus.BAD_REQUEST, "MSG-E014"));
    }

    private ApiException quaSoTep() {
        return ApiException.tao(HttpStatus.BAD_REQUEST, "MSG-E026", TepHoSoService.SO_TEP_TOI_DA);
    }

    /** Trả false khi request khác đã nộp hồ sơ này trong lúc ghi tệp. */
    private boolean ghiHoSo(UUID id, ChuanBi chuanBi, List<TepHoSo> cacTep, UUID idNguoiDung) {
        // Khóa theo ID vì hồ sơ mới chưa có dòng để khóa.
        hoSoRepository.khoaTaoNhap(id.toString());
        HoSo hoSo = hoSoRepository.timVaKhoa(id, idNguoiDung).orElse(null);
        // Lấy giờ sau khi khóa: tệp tab khác thêm vào nháp trong lúc ghi kho vẫn thuộc lượt nộp này.
        Instant thoiDiem = clock.instant();
        if (hoSo == null) {
            if (chuanBi.laNhap()) throw ApiException.tao(HttpStatus.CONFLICT, "MSG-E011");
            if (hoSoRepository.existsById(id)) throw hoSoService.khongThayHoSo();
            hoSo = hoSoRepository.save(chuanBi.banTam());
        } else if (hoSo.getTrangThai() != TrangThaiHoSo.DRAFT) {
            return false;
        } else {
            hoSo.capNhatToKhai(chuanBi.banTam().getDuLieuToKhai(), idNguoiDung, thoiDiem);
        }
        luuTep(id, cacTep);
        hoSoService.kiemTraDuGiayTo(hoSo, tepHoSoRepository.layMaGiayToDaDinhKem(id));

        LocalDate ngayNop = LocalDate.ofInstant(thoiDiem, MUI_GIO_VN);
        hoSo.nop(maHoSoGenerator.sinhMa(ngayNop, idNguoiDung),
                hanGiaiQuyetCalculator.tinhHan(ngayNop, hoSo.getThuTuc().getSoNgayXuLy()), idNguoiDung, thoiDiem);
        lichSuHoSoRepository.save(LichSuHoSo.tao(id, idNguoiDung, LichSuHoSo.THAO_TAC_NOP,
                chuanBi.laNhap() ? TrangThaiHoSo.DRAFT : null, TrangThaiHoSo.SUBMITTED, null, thoiDiem));
        log.info("application.submitted id={} code={}", id, hoSo.getMaHoSo());
        return true;
    }
}
