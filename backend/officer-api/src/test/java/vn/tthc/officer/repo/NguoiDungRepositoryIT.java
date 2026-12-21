/** Kiểm thử ánh xạ JPA, truy vấn và ràng buộc DB của NGUOI_DUNG trên officer-api. */
package vn.tthc.officer.repo;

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
import vn.tthc.officer.domain.NguoiDung;
import vn.tthc.officer.domain.NguoiDungStatus;
import vn.tthc.officer.domain.VaiTro;
import vn.tthc.officer.test.PostgresTestcontainer;

@SpringBootTest
@Import(PostgresTestcontainer.class)
@ActiveProfiles("test")
class NguoiDungRepositoryIT {

    private static final AtomicLong SEQ = new AtomicLong(System.nanoTime() % 1_000_000_000L);
    private static final UUID CAN_BO_ID = UUID.fromString("d1b9f3d3-b7b9-4883-aa37-9a6aef14d0df");

    @Autowired
    private NguoiDungRepository nguoiDungRepository;

    @Test
    void timTheoTenDangNhap_docDuocCanBoVaAdminMau() {
        NguoiDung canBo = nguoiDungRepository.findByTenDangNhap("canbo1").orElseThrow();
        assertThat(canBo.getHoTen()).isEqualTo("Lê Văn Cường");
        assertThat(canBo.getVaiTro()).isEqualTo(VaiTro.OFFICER);
        assertThat(canBo.getDonVi()).isEqualTo("Công an phường Ba Đình");
        assertThat(canBo.getTrangThai()).isEqualTo(NguoiDungStatus.ACTIVE);

        NguoiDung admin = nguoiDungRepository.findByTenDangNhap("admin").orElseThrow();
        assertThat(admin.getVaiTro()).isEqualTo(VaiTro.ADMIN);
        assertThat(admin.getTrangThai()).isEqualTo(NguoiDungStatus.ACTIVE);
    }

    @Test
    void timTheoTenDangNhap_khongTonTaiTraVeRong() {
        assertThat(nguoiDungRepository.findByTenDangNhap("khong-ton-tai")).isEmpty();
    }

    @Test
    void luuCanBoMoi_vaViPhamCheckConstraintKhiTuChoiKhongCoGhiChu() {
        String username = "cb_test_" + SEQ.incrementAndGet();
        NguoiDung moi = new NguoiDung(username, "$2a$10$hashMauChoKiemThu1234567890", "Cán Bộ Test", VaiTro.OFFICER);
        moi.setDonVi("Công an phường Ba Đình");
        moi.setEmail(username + "@example.com");
        nguoiDungRepository.saveAndFlush(moi);

        NguoiDung daLuu = nguoiDungRepository.findByTenDangNhap(username).orElseThrow();
        assertThat(daLuu.getDonVi()).isEqualTo("Công an phường Ba Đình");
        assertThat(daLuu.getNguoiTao()).isEqualTo(daLuu.getMaNguoiDung());

        daLuu.setTrangThai(NguoiDungStatus.REJECTED);
        daLuu.capNhatThongTinDuyet(CAN_BO_ID, Instant.now(), null);
        assertThatThrownBy(() -> nguoiDungRepository.saveAndFlush(daLuu))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
