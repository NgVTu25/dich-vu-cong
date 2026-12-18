/* DD-BAT-CM-001 – hết hiệu lực hộ gia đình và thành viên hộ quá hạn (UT-119..122). Mỗi test rollback. */
package vn.tthc.officer.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import vn.tthc.officer.test.PostgresTestcontainer;

@SpringBootTest
@Import(PostgresTestcontainer.class)
@ActiveProfiles("test")
@Transactional
class HetHanHoGiaDinhServiceTest {

    static final UUID ADMIN = UUID.fromString("251443e3-c1c9-439a-9581-b21f6bfdaf10");
    static final LocalDate NGAY_CHAY = LocalDate.of(2027, 7, 1);

    @Autowired HetHanHoGiaDinhService service;
    @Autowired JdbcTemplate jdbc;

    UUID ho(String maHo, LocalDate hieuLucDen) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO HO_GIA_DINH (ID, MA_HO, LOAI_HO, SO_CCCD_CHU_HO, MA_TINH, TEN_TINH, MA_XA, TEN_XA,
                                         DIA_CHI_CHI_TIET, HIEU_LUC_TU, HIEU_LUC_DEN, NGUOI_TAO, NGUOI_SUA)
                VALUES (?, ?, 'TAM_TRU', '001090000001', 1, 'Thành phố Hà Nội', 4, 'Phường Ba Đình',
                        'Số 99 phố Test', DATE '2026-01-01', ?, ?, ?)""", id, maHo, hieuLucDen, ADMIN, ADMIN);
        return id;
    }

    UUID thanhVien(UUID hoId, String cccd, String quanHe, LocalDate hieuLucDen, LocalDate ngayRoiHo) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO THANH_VIEN_HO (ID, ID_HO_GIA_DINH, SO_CCCD, QUAN_HE_VOI_CHU_HO, NGAY_VAO_HO,
                                           NGAY_ROI_HO, HIEU_LUC_DEN, DANG_CU_TRU, NGUOI_TAO, NGUOI_SUA)
                VALUES (?, ?, ?, ?, DATE '2026-01-01', ?, ?, TRUE, ?, ?)""",
                id, hoId, cccd, quanHe, ngayRoiHo, hieuLucDen, ADMIN, ADMIN);
        return id;
    }

    Map<String, Object> hoRow(UUID id) {
        return jdbc.queryForMap("SELECT TRANG_THAI, NGUOI_SUA FROM HO_GIA_DINH WHERE ID = ?", id);
    }

    Map<String, Object> tvRow(UUID id) {
        return jdbc.queryForMap("SELECT DANG_CU_TRU, NGAY_ROI_HO, NGUOI_SUA FROM THANH_VIEN_HO WHERE ID = ?", id);
    }

    static LocalDate date(Object v) {
        return v == null ? null : ((java.sql.Date) v).toLocalDate();
    }

    @Test
    void UT_119_expired_household_becomes_inactive_and_members_leave() {
        UUID ho = ho("TEST-119", LocalDate.of(2027, 6, 30));
        UUID chuHo = thanhVien(ho, "001090000001", "CHU_HO", null, null);
        UUID vo = thanhVien(ho, "001192000002", "VO_CHONG", LocalDate.of(2027, 6, 15), null);

        HetHanHoGiaDinhService.Result r = service.run(NGAY_CHAY);

        assertThat(hoRow(ho).get("trang_thai")).isEqualTo("INACTIVE");
        assertThat(hoRow(ho).get("nguoi_sua")).isEqualTo(ADMIN);
        assertThat(tvRow(chuHo).get("dang_cu_tru")).isEqualTo(false);
        assertThat(date(tvRow(chuHo).get("ngay_roi_ho"))).isEqualTo(LocalDate.of(2027, 6, 30));
        assertThat(tvRow(vo).get("dang_cu_tru")).isEqualTo(false);
        assertThat(date(tvRow(vo).get("ngay_roi_ho"))).isEqualTo(LocalDate.of(2027, 6, 15));
        assertThat(r.hoGiaDinh()).isGreaterThanOrEqualTo(1);
        assertThat(r.thanhVien()).isGreaterThanOrEqualTo(2);
    }

    @Test
    void UT_120_last_valid_day_and_no_end_date_stay_active() {
        UUID hoA = ho("TEST-120A", NGAY_CHAY);
        UUID tvA = thanhVien(hoA, "001090000001", "CHU_HO", null, null);
        UUID hoB = ho("TEST-120B", null);
        UUID tvB = thanhVien(hoB, "001090000001", "CHU_HO", null, null);

        service.run(NGAY_CHAY);

        assertThat(hoRow(hoA).get("trang_thai")).isEqualTo("ACTIVE");
        assertThat(hoRow(hoB).get("trang_thai")).isEqualTo("ACTIVE");
        assertThat(tvRow(tvA).get("dang_cu_tru")).isEqualTo(true);
        assertThat(tvRow(tvB).get("dang_cu_tru")).isEqualTo(true);
    }

    @Test
    void UT_121_expired_member_leaves_while_household_stays_active() {
        UUID ho = ho("TEST-121", null);
        UUID x = thanhVien(ho, "001090000001", "CHU_HO", LocalDate.of(2027, 6, 30), null);
        UUID y = thanhVien(ho, "001192000002", "VO_CHONG", LocalDate.of(2027, 6, 30), LocalDate.of(2027, 6, 20));

        service.run(NGAY_CHAY);

        assertThat(hoRow(ho).get("trang_thai")).isEqualTo("ACTIVE");
        assertThat(tvRow(x).get("dang_cu_tru")).isEqualTo(false);
        assertThat(date(tvRow(x).get("ngay_roi_ho"))).isEqualTo(LocalDate.of(2027, 6, 30));
        assertThat(tvRow(y).get("dang_cu_tru")).isEqualTo(false);
        assertThat(date(tvRow(y).get("ngay_roi_ho"))).isEqualTo(LocalDate.of(2027, 6, 20));
    }

    @Test
    void UT_122_second_run_changes_nothing() {
        UUID ho = ho("TEST-122", LocalDate.of(2027, 6, 30));
        UUID tv = thanhVien(ho, "001090000001", "CHU_HO", null, null);
        service.run(NGAY_CHAY);
        Map<String, Object> hoAfter = jdbc.queryForMap("SELECT * FROM HO_GIA_DINH WHERE ID = ?", ho);
        Map<String, Object> tvAfter = jdbc.queryForMap("SELECT * FROM THANH_VIEN_HO WHERE ID = ?", tv);

        HetHanHoGiaDinhService.Result r = service.run(NGAY_CHAY);

        assertThat(r).isEqualTo(new HetHanHoGiaDinhService.Result(0, 0));
        assertThat(jdbc.queryForMap("SELECT * FROM HO_GIA_DINH WHERE ID = ?", ho)).isEqualTo(hoAfter);
        assertThat(jdbc.queryForMap("SELECT * FROM THANH_VIEN_HO WHERE ID = ?", tv)).isEqualTo(tvAfter);
    }
}
