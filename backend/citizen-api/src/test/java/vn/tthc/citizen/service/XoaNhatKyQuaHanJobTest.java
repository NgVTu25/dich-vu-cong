/** Kiểm thử BAT-CM-003. */
package vn.tthc.citizen.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import vn.tthc.citizen.test.PostgresTestcontainer;

@SpringBootTest
@Import(PostgresTestcontainer.class)
@ActiveProfiles("test")
@ExtendWith(OutputCaptureExtension.class)
class XoaNhatKyQuaHanJobTest {

    static final Clock DONG_HO = Clock.fixed(Instant.parse("2026-12-28T03:00:00Z"), ZoneOffset.UTC);

    @Autowired NamedParameterJdbcTemplate jdbc;
    @Autowired JdbcTemplate jdbcThuong;
    @Autowired PlatformTransactionManager quanLyGiaoDich;

    void them(String thoiDiem) {
        jdbcThuong.update("INSERT INTO NHAT_KY_THAO_TAC (ID, THOI_DIEM, THAO_TAC) VALUES (gen_random_uuid(), ?, 'LOGIN_FAILED')",
                Timestamp.from(Instant.parse(thoiDiem)));
    }

    @Test
    void UT_253_chiXoaDongTruocMoc(CapturedOutput output) {
        jdbcThuong.update("DELETE FROM NHAT_KY_THAO_TAC");
        them("2025-12-28T02:59:59Z");
        them("2025-12-28T03:00:00Z");
        them("2026-12-28T02:00:00Z");
        var job = new XoaNhatKyQuaHanJob(jdbc, quanLyGiaoDich, DONG_HO);

        job.chay();
        job.chay();

        assertThat(jdbcThuong.queryForObject("SELECT count(*) FROM NHAT_KY_THAO_TAC", Integer.class)).isEqualTo(2);
        assertThat(output.getAll().lines().filter(l -> l.contains("audit.expired.deleted")))
                .singleElement().asString().contains("count=1");
        jdbcThuong.update("DELETE FROM NHAT_KY_THAO_TAC");
    }

    @Test
    void UT_254_loiCsdl_khongNemRaNgoai(CapturedOutput output) {
        NamedParameterJdbcTemplate hong = mock(NamedParameterJdbcTemplate.class);
        when(hong.update(anyString(), anyMap())).thenThrow(new DataAccessResourceFailureException("CSDL lỗi"));

        new XoaNhatKyQuaHanJob(hong, quanLyGiaoDich, DONG_HO).chay();

        assertThat(output.getAll()).contains("audit.expired.failed");
    }
}
