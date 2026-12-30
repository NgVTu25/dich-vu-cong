/** Kiểm thử lược đồ hồ sơ và 4 biểu mẫu do migration V5, V6, V9, V25 tạo (TBL-002, TBL-008) trên PostgreSQL thật. */
package vn.tthc.citizen.hoso;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import vn.tthc.citizen.test.PostgresTestcontainer;

@SpringBootTest
@Import(PostgresTestcontainer.class)
@ActiveProfiles("test")
class HoSoMigrationIT {

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private DataSource dataSource;

    private void themHoSo(String trangThai) {
        jdbc.update("""
                INSERT INTO HO_SO (ID, ID_THU_TUC, ID_NGUOI_NOP, TRANG_THAI, PHIEN_BAN_BIEU_MAU, NGUOI_TAO, NGUOI_SUA)
                SELECT ?, t.ID, n.ID, ?, t.PHIEN_BAN, n.ID, n.ID
                  FROM THU_TUC t, NGUOI_DUNG n
                 WHERE t.MA_THU_TUC = 'TAM_VANG' AND n.SO_CCCD = '001090000001'
                """, UUID.randomUUID(), trangThai);
    }

    @Test
    void dangApDungDung4ThuTuc() {
        assertThat(jdbc.queryForList("SELECT MA_THU_TUC FROM THU_TUC WHERE DANG_AP_DUNG ORDER BY MA_THU_TUC", String.class))
                .containsExactly("GPLX", "TAM_TRU", "TAM_VANG", "THUONG_TRU");
    }

    /** Thiếu initEmpty thì người đăng ký tạm trú một mình không nộp được (DD-SCR-CIT-003 QA-04). */
    @Test
    void bieuMauTamTru_haiBangDuocDeTrong() {
        assertThat(jdbc.queryForList("""
                SELECT bang ->> 'key'
                  FROM THU_TUC, jsonb_path_query(BIEU_MAU_JSON, 'strict $.** ? (@.type == "datagrid" && @.initEmpty == true)') AS bang
                 WHERE MA_THU_TUC = 'TAM_TRU'
                """, String.class)).containsExactlyInAnyOrder("thanhVienCungThayDoi", "danhSachXinYKien");
    }

    @Test
    void bieuMauThuongTru_bonBangDuocDeTrong() {
        assertThat(jdbc.queryForList("""
                SELECT bang ->> 'key'
                  FROM THU_TUC, jsonb_path_query(BIEU_MAU_JSON, 'strict $.** ? (@.type == "datagrid" && @.initEmpty == true)') AS bang
                 WHERE MA_THU_TUC = 'THUONG_TRU'
                """, String.class)).containsExactlyInAnyOrder(
                "quaTrinhSongLamViec", "nguoiThanRuotThit", "thanhVienCungThayDoi", "danhSachXinYKien");
    }

    @Test
    void hoSo_choPhepNhapChuaCoMaVaChoBoSung() {
        assertThatCode(() -> {
            themHoSo("DRAFT");
            themHoSo("NEED_SUPPLEMENT");
        }).doesNotThrowAnyException();
    }

    @Test
    void hoSo_tuChoiTrangThaiCu() {
        assertThatThrownBy(() -> themHoSo("SUPPLEMENT_REQUIRED")).isInstanceOf(DataIntegrityViolationException.class);
    }

    /** Chạy riêng trong một schema: dừng ở V11, tạo hồ sơ của phiên bản cũ rồi mới chạy tới V14. */
    @Test
    void UT_188_V14_backfillsVersionsOfExistingApplications() {
        flyway("11").migrate();
        for (int phienBan = 1; phienBan <= 3; phienBan++) {
            jdbc.update("""
                    INSERT INTO ut188.HO_SO (ID, ID_THU_TUC, ID_NGUOI_NOP, TRANG_THAI, PHIEN_BAN_BIEU_MAU, NGUOI_TAO, NGUOI_SUA)
                    SELECT gen_random_uuid(), t.ID, n.ID, 'DRAFT', ?, n.ID, n.ID
                      FROM ut188.THU_TUC t, ut188.NGUOI_DUNG n
                     WHERE t.MA_THU_TUC = 'TAM_TRU' AND n.SO_CCCD = '001090000001'""", phienBan);
        }
        flyway("14").migrate();

        int dangApDung = jdbc.queryForObject("SELECT PHIEN_BAN FROM ut188.THU_TUC WHERE MA_THU_TUC = 'TAM_TRU'", Integer.class);
        assertThat(jdbc.queryForList("""
                SELECT b.PHIEN_BAN || ' ' || b.TRANG_THAI FROM ut188.BIEU_MAU_THU_TUC b
                  JOIN ut188.THU_TUC t ON t.ID = b.ID_THU_TUC
                 WHERE t.MA_THU_TUC = 'TAM_TRU' AND b.PHIEN_BAN <= 3 ORDER BY b.PHIEN_BAN""", String.class))
                .containsExactly(java.util.stream.IntStream.rangeClosed(1, 3)
                        .mapToObj(v -> v + (v == dangApDung ? " ACTIVE" : " ARCHIVED")).toArray(String[]::new));
        assertThatThrownBy(() -> jdbc.update("""
                UPDATE ut188.HO_SO SET PHIEN_BAN_BIEU_MAU = 99""")).isInstanceOf(DataIntegrityViolationException.class);
    }

    private Flyway flyway(String target) {
        return Flyway.configure().dataSource(dataSource).schemas("ut188").defaultSchema("ut188")
                .locations("filesystem:../../database/migrations").target(target).load();
    }
}
