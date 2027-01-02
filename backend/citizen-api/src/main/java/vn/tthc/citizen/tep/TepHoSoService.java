/*
 * Tải lên, xóa, tải về tệp đính kèm (F-CIT-005). Không tin tên tệp và Content-Type của trình duyệt: loại tệp xác định
 * bằng byte đầu tệp, khóa trên kho lưu trữ là UUID. Chỉ gọi kho ngoài transaction, để kho chậm không chiếm kết nối CSDL.
 */
package vn.tthc.citizen.tep;

import java.io.IOException;
import java.io.InputStream;
import org.springframework.web.multipart.MultipartFile;
import vn.tthc.citizen.common.LuuTruS3Exception;
import vn.tthc.citizen.hoso.HoSoService;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.tthc.citizen.thutuc.GiayToYeuCau;
import vn.tthc.citizen.hoso.HoSo;
import vn.tthc.citizen.hoso.HoSoRepository;
import vn.tthc.citizen.hoso.TrangThaiHoSo;
import vn.tthc.citizen.nhatky.DongNhatKy;
import vn.tthc.citizen.nhatky.NhatKyThaoTacService;
import vn.tthc.citizen.nhatky.ThaoTac;
import vn.tthc.citizen.xacthuc.CurrentUser;
import vn.tthc.citizen.common.ApiException;
import vn.tthc.citizen.hoso.HoSoDtos.ThongTinTep;
import vn.tthc.citizen.tep.KiemTraTep.TepDaKiemTra;

@Service
public class TepHoSoService {

    private static final int SO_TEP_TOI_DA = 5; // cho mỗi loại giấy tờ trong một lượt nộp (QA-27)
    private static final Logger log = LoggerFactory.getLogger(TepHoSoService.class);

    private final HoSoService hoSoService;
    private final HoSoRepository hoSoRepository;
    private final TepHoSoRepository tepHoSoRepository;
    private final LuuTruS3Service luuTruS3Service;
    private final TransactionTemplate giaoDich;
    private final Clock clock;
    private final NhatKyThaoTacService nhatKy;

    public TepHoSoService(HoSoService hoSoService, HoSoRepository hoSoRepository,
                          TepHoSoRepository tepHoSoRepository, LuuTruS3Service luuTruS3Service,
                          PlatformTransactionManager quanLyGiaoDich, Clock clock, NhatKyThaoTacService nhatKy) {
        this.hoSoService = hoSoService;
        this.hoSoRepository = hoSoRepository;
        this.tepHoSoRepository = tepHoSoRepository;
        this.luuTruS3Service = luuTruS3Service;
        this.giaoDich = new TransactionTemplate(quanLyGiaoDich);
        this.giaoDich.setTimeout(5);
        this.clock = clock;
        this.nhatKy = nhatKy;
    }

    /** Xóa hẳn hồ sơ còn nháp của người đăng nhập; lịch sử và tệp đính kèm xóa theo khóa ngoại (ON DELETE CASCADE). */
    public void xoaHoSoNhap(UUID idHoSo) {
        List<TepHoSo> tepDaXoa = giaoDich.execute(t -> {
            HoSo hoSo = hoSoService.khoaHoSoDuocSua(idHoSo);
            // Hồ sơ chờ bổ sung sửa được nhưng đã được tiếp nhận, không được xóa.
            if (hoSo.getTrangThai() != TrangThaiHoSo.DRAFT) throw ApiException.tao(HttpStatus.CONFLICT, "MSG-E011");
            List<TepHoSo> cacTep = tepHoSoRepository.findByIdHoSoOrderByNgayTaiAscIdAsc(idHoSo);
            nhatKy.ghiNgay(List.of(DongNhatKy.veHoSo(ThaoTac.APPLICATION_DELETE, CurrentUser.layMaNguoiDung(), idHoSo, null)));
            hoSoRepository.delete(hoSo);
            return cacTep;
        });
        tepDaXoa.forEach(this::xoaTrenKho);
        log.info("application.draft.deleted id={}", idHoSo);
    }

    public record NoiDungTep(String tenTep, String loaiTep, InputStream noiDung) {}

    /** Kiểm tra quyền, trạng thái, số tệp và dung lượng trước, rồi mới đọc nội dung vào bộ nhớ và ghi lên kho. */
    public ThongTinTep taiLen(UUID idHoSo, String maGiayTo, MultipartFile tepGui) throws IOException {
        GiayToYeuCau giayTo = giaoDich.execute(t -> {
            GiayToYeuCau yeuCau = timGiayTo(idHoSo, maGiayTo);
            if (tepHoSoRepository.demTepLuotNay(idHoSo, maGiayTo.trim()) >= SO_TEP_TOI_DA) {
                throw loiTep("MSG-E026", SO_TEP_TOI_DA);
            }
            return yeuCau;
        });
        TepDaKiemTra daKiemTra = KiemTraTep.kiemTra(giayTo, tepGui);
        byte[] noiDung = daKiemTra.noiDung();

        UUID idNguoiDung = CurrentUser.layMaNguoiDung();
        Instant thoiDiem = clock.instant();
        TepHoSo tep = TepHoSo.tao(idHoSo, maGiayTo.trim(), daKiemTra.tenTep(), daKiemTra.loaiTep(), daKiemTra.duoiTep(),
                noiDung.length, idNguoiDung, thoiDiem);
        luuTruS3Service.ghi(tep.getKhoaLuuTru(), noiDung, tep.getLoaiTep());
        try {
            giaoDich.executeWithoutResult(t -> luuTep(idHoSo, tep, idNguoiDung, thoiDiem));
        } catch (ApiException e) {
            // Chỉ xóa khi chắc chắn đã rollback. Lỗi CSDL có thể xảy ra sau khi commit, để DonTepMoCoiJob dọn sau.
            xoaTrenKho(tep);
            throw e;
        }
        log.info("document.uploaded applicationId={} documentId={} size={}", idHoSo, tep.getId(), noiDung.length);
        return ThongTinTep.tao(tep);
    }

    private GiayToYeuCau timGiayTo(UUID idHoSo, String maGiayTo) {
        HoSo hoSo = hoSoService.timHoSoCuaToi(idHoSo);
        HoSoService.kiemTraDuocSua(hoSo);
        if (maGiayTo == null || maGiayTo.isBlank()) throw loiTep("MSG-E008", "thành phần hồ sơ");
        return hoSoService.docGiayToYeuCau(hoSo.getThuTuc()).stream()
                .filter(g -> g.maGiayTo().equals(maGiayTo.trim()))
                .findFirst().orElseThrow(() -> loiTep("MSG-E014"));
    }

    private void luuTep(UUID idHoSo, TepHoSo tep, UUID idNguoiDung, Instant thoiDiem) {
        // Hồ sơ có thể vừa được nộp trong lúc ghi lên kho, nên kiểm tra lại ngay trước khi lưu.
        if (hoSoRepository.capNhatNgaySuaNeuDuocSua(idHoSo, idNguoiDung, thoiDiem) == 0) {
            throw ApiException.tao(HttpStatus.CONFLICT, "MSG-E011");
        }
        // Đếm sau khi UPDATE ở trên đã khóa dòng hồ sơ, nên hai lần tải cùng lúc không thể cùng vượt giới hạn.
        if (tepHoSoRepository.demTepLuotNay(idHoSo, tep.getMaGiayTo()) >= SO_TEP_TOI_DA) {
            throw loiTep("MSG-E026", SO_TEP_TOI_DA);
        }
        tepHoSoRepository.save(tep);
    }

    public void xoa(UUID idHoSo, UUID idTep) {
        TepHoSo tepDaXoa = giaoDich.execute(t -> {
            HoSo hoSo = hoSoService.khoaHoSoDuocSua(idHoSo);
            TepHoSo tep = timTep(idHoSo, idTep);
            if (hoSo.daNopTep(tep)) throw ApiException.tao(HttpStatus.CONFLICT, "MSG-E011");
            tepHoSoRepository.delete(tep);
            hoSo.capNhatNgaySua(CurrentUser.layMaNguoiDung(), clock.instant());
            return tep;
        });
        xoaTrenKho(tepDaXoa);
        log.info("document.deleted applicationId={} documentId={}", idHoSo, idTep);
    }

    /** Không mở transaction để không giữ kết nối CSDL trong lúc đọc kho lưu trữ. */
    public NoiDungTep taiVe(UUID idHoSo, UUID idTep) {
        hoSoService.timHoSoCuaToi(idHoSo);
        TepHoSo tep = timTep(idHoSo, idTep);
        return new NoiDungTep(tep.getTenTep(), tep.getLoaiTep(), luuTruS3Service.doc(tep.getKhoaLuuTru()));
    }

    private TepHoSo timTep(UUID idHoSo, UUID idTep) {
        return tepHoSoRepository.findByIdAndIdHoSo(idTep, idHoSo)
                .orElseThrow(() -> ApiException.tao(HttpStatus.NOT_FOUND, "MSG-E010", "tệp đính kèm"));
    }

    /** Kho lỗi thì chỉ còn tệp mồ côi, không làm hỏng thao tác của người dân. */
    private void xoaTrenKho(TepHoSo tep) {
        try {
            luuTruS3Service.xoa(tep.getKhoaLuuTru());
        } catch (LuuTruS3Exception e) {
            log.warn("document.cleanup.failed documentId={}", tep.getId());
        }
    }

    private static ApiException loiTep(String code, Object... args) {
        return ApiException.tao(HttpStatus.BAD_REQUEST, code, args);
    }
}
