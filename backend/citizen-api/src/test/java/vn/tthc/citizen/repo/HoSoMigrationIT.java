/** Kiểm thử lược đồ hồ sơ và 3 biểu mẫu do migration V5, V6, V9 tạo (TBL-002, TBL-008) trên PostgreSQL thật. */
package vn.tthc.citizen.repo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;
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

    private void themHoSo(String trangThai) {
        jdbc.update("""
                INSERT INTO HO_SO (ID, ID_THU_TUC, ID_NGUOI_NOP, TRANG_THAI, PHIEN_BAN_BIEU_MAU, NGUOI_TAO, NGUOI_SUA)
                SELECT ?, t.ID, n.ID, ?, t.PHIEN_BAN, n.ID, n.ID
                  FROM THU_TUC t, NGUOI_DUNG n
                 WHERE t.MA_THU_TUC = 'TAM_VANG' AND n.SO_CCCD = '001090000001'
                """, UUID.randomUUID(), trangThai);
    }

    @Test
    void dangApDungDung3ThuTuc() {
        assertThat(jdbc.queryForList("SELECT MA_THU_TUC FROM THU_TUC WHERE DANG_AP_DUNG ORDER BY MA_THU_TUC", String.class))
                .containsExactly("GPLX", "TAM_TRU", "TAM_VANG");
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
}
