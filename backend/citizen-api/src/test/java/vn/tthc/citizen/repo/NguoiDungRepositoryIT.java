/**
 * Kiểm thử ánh xạ JPA, truy vấn và ràng buộc DB của bảng NGUOI_DUNG (migration V3)
 * trên PostgreSQL thật (Testcontainers).
 */
package vn.tthc.citizen.repo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;
import vn.tthc.citizen.domain.NguoiDung;
import vn.tthc.citizen.domain.NguoiDungStatus;
import vn.tthc.citizen.domain.VaiTro;
import vn.tthc.citizen.test.PostgresTestcontainer;

@SpringBootTest
@Import(PostgresTestcontainer.class)
@ActiveProfiles("test")
class NguoiDungRepositoryIT {

    private static final AtomicLong SEQ = new AtomicLong(System.nanoTime() % 1_000_000_000L);
    private static final UUID CAN_BO_ID = UUID.fromString("d1b9f3d3-b7b9-4883-aa37-9a6aef14d0df");

    @Autowired
    private NguoiDungRepository nguoiDungRepository;

    private NguoiDung taoNguoiDungMau(String cccd, String email) {
        NguoiDung nguoiDung = new NguoiDung(cccd, "$2a$10$hashMauChoKiemThu1234567890", "Nguyễn Văn Test", VaiTro.CITIZEN);
        nguoiDung.setSoCanCuocCongDan(cccd);
        nguoiDung.setEmail(email);
        nguoiDung.setSoDienThoai("0912345678");
        nguoiDung.setDiaChi(1, "Thành phố Hà Nội", 4, "Phường Ba Đình", "Số 1 Hoàng Hoa Thám");
        nguoiDung.setTrangThai(NguoiDungStatus.PENDING);
        nguoiDung.setNguoiTao(nguoiDung.getMaNguoiDung());
        return nguoiDung;
    }

    private static String sinhCccd() {
        return String.format("%012d", 800_000_000_000L + SEQ.incrementAndGet() % 99_999_999_999L);
    }

    @Test
    void timTheoTenDangNhap_docDuocCongDanMauDaChuanHoa() {
        NguoiDung congDan = nguoiDungRepository.findByTenDangNhap("001090000001").orElseThrow();
        assertThat(congDan.getHoTen()).isEqualTo("Nguyễn Văn An");
        assertThat(congDan.getSoCanCuocCongDan()).isEqualTo("001090000001");
        assertThat(congDan.getVaiTro()).isEqualTo(VaiTro.CITIZEN);
        assertThat(congDan.getTrangThai()).isEqualTo(NguoiDungStatus.ACTIVE);
        assertThat(congDan.getNguoiTao()).isEqualTo(congDan.getMaNguoiDung());
        assertThat(congDan.getNguoiSua()).isEqualTo(congDan.getMaNguoiDung());
    }

    @Test
    void luuVaCapNhatDuyet_duDayDuTruongVaAudit() {
        String cccd = sinhCccd();
        String email = "nguoidung-" + cccd + "@example.com";
        NguoiDung nguoiDung = taoNguoiDungMau(cccd, email);
        nguoiDungRepository.saveAndFlush(nguoiDung);

        assertThat(nguoiDungRepository.existsBySoCanCuocCongDanOrTenDangNhapOrEmailIgnoreCase(
                cccd, "khac", "khac@example.com")).isTrue();
        assertThat(nguoiDungRepository.existsBySoCanCuocCongDanOrTenDangNhapOrEmailIgnoreCase(
                "000000000000", "khac", email.toUpperCase())).isTrue();
        assertThat(nguoiDungRepository.existsBySoCanCuocCongDanOrTenDangNhapOrEmailIgnoreCase(
                "000000000000", "khac", "khong-ton-tai@example.com")).isFalse();

        Instant thoiDiemDuyet = Instant.now();
        nguoiDung.setTrangThai(NguoiDungStatus.ACTIVE);
        nguoiDung.capNhatThongTinDuyet(CAN_BO_ID, thoiDiemDuyet, "Hồ sơ hợp lệ");
        nguoiDung.capNhatNgaySua(CAN_BO_ID);
        nguoiDungRepository.saveAndFlush(nguoiDung);

        NguoiDung daLuu = nguoiDungRepository.findByTenDangNhap(cccd).orElseThrow();
        assertThat(daLuu.getMaTinh()).isEqualTo(1);
        assertThat(daLuu.getTenXa()).isEqualTo("Phường Ba Đình");
        assertThat(daLuu.getTrangThai()).isEqualTo(NguoiDungStatus.ACTIVE);
        assertThat(daLuu.getMaNguoiDuyet()).isEqualTo(CAN_BO_ID);
        assertThat(daLuu.getGhiChuDuyet()).isEqualTo("Hồ sơ hợp lệ");
        assertThat(daLuu.getNguoiSua()).isEqualTo(CAN_BO_ID);
    }

    @Test
    void trungCccdHoacEmailKhacHoaThuong_nemDataIntegrityViolationException() {
        String cccd = sinhCccd();
        String email = "dup-" + cccd + "@example.com";
        nguoiDungRepository.saveAndFlush(taoNguoiDungMau(cccd, email));

        String cccdKhac = sinhCccd();
        NguoiDung trungCccd = taoNguoiDungMau(cccdKhac, "email-khac-" + cccdKhac + "@example.com");
        trungCccd.setSoCanCuocCongDan(cccd);
        assertThatThrownBy(() -> nguoiDungRepository.saveAndFlush(trungCccd))
                .isInstanceOf(DataIntegrityViolationException.class);

        String cccdKhac2 = sinhCccd();
        NguoiDung trungEmail = taoNguoiDungMau(cccdKhac2, email.toUpperCase());
        assertThatThrownBy(() -> nguoiDungRepository.saveAndFlush(trungEmail))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void kiemTraTrung_emailNull_khongKhopTaiKhoanKhongCoEmail() {
        // Dữ liệu mẫu có tài khoản không email (cán bộ, admin): null không được coi là trùng.
        String cccd = sinhCccd();
        assertThat(nguoiDungRepository.existsBySoCanCuocCongDanOrTenDangNhapOrEmailIgnoreCase(
                cccd, cccd, null)).isFalse();
        assertThat(nguoiDungRepository.existsBySoCanCuocCongDanOrTenDangNhapOrEmailIgnoreCase(
                null, cccd, null)).isFalse();
        // Vẫn phát hiện trùng CCCD khi email null.
        assertThat(nguoiDungRepository.existsBySoCanCuocCongDanOrTenDangNhapOrEmailIgnoreCase(
                "001090000001", cccd, null)).isTrue();
    }

    @Test
    void trungChiTenDangNhap_nemDataIntegrityViolationException() {
        String cccd = sinhCccd();
        nguoiDungRepository.saveAndFlush(taoNguoiDungMau(cccd, "user-" + cccd + "@example.com"));

        String cccdKhac = sinhCccd();
        NguoiDung trungTenDangNhap = taoNguoiDungMau(cccd, "user-" + cccdKhac + "@example.com");
        trungTenDangNhap.setSoCanCuocCongDan(cccdKhac);
        assertThatThrownBy(() -> nguoiDungRepository.saveAndFlush(trungTenDangNhap))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void tenDangNhap_khongTonTaiTraRong_vaKiemTraTrungChiTheoTenDangNhap() {
        assertThat(nguoiDungRepository.findByTenDangNhap("khong-ton-tai")).isEmpty();
        assertThat(nguoiDungRepository.existsBySoCanCuocCongDanOrTenDangNhapOrEmailIgnoreCase(
                null, "canbo1", null)).isTrue();
        assertThat(nguoiDungRepository.existsBySoCanCuocCongDanOrTenDangNhapOrEmailIgnoreCase(
                null, null, null)).isFalse();
    }

    @Test
    void taoMoiKhongGoiSetNguoiTao_luuDuocVaNguoiTaoLaChinhNo() {
        String cccd = sinhCccd();
        NguoiDung nguoiDung = new NguoiDung(cccd, "$2a$10$hashMauChoKiemThu1234567890", "Nguyễn Văn Test", VaiTro.CITIZEN);
        nguoiDung.setSoCanCuocCongDan(cccd);

        nguoiDungRepository.saveAndFlush(nguoiDung);

        NguoiDung daLuu = nguoiDungRepository.findByTenDangNhap(cccd).orElseThrow();
        assertThat(daLuu.getNguoiTao()).isEqualTo(daLuu.getMaNguoiDung());
        assertThat(daLuu.getNguoiSua()).isEqualTo(daLuu.getMaNguoiDung());
    }

    @Test
    void tuChoiKhongCoGhiChu_viPhamCheckConstraint() {
        String cccd = sinhCccd();
        NguoiDung biTuChoi = taoNguoiDungMau(cccd, "reject-" + cccd + "@example.com");
        biTuChoi.setTrangThai(NguoiDungStatus.REJECTED);
        biTuChoi.capNhatThongTinDuyet(CAN_BO_ID, Instant.now(), null);

        assertThatThrownBy(() -> nguoiDungRepository.saveAndFlush(biTuChoi))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
