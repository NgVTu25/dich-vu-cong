/* DD-BAT-CM-001 – lập lịch: ngày chạy theo giờ VN, lỗi không ném ra ngoài (UT-123, UT-124). */
package vn.tthc.officer.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.dao.DataAccessResourceFailureException;

@ExtendWith(OutputCaptureExtension.class)
class HetHanHoGiaDinhJobTest {

    static final Clock CLOCK = Clock.fixed(Instant.parse("2027-06-30T17:30:00Z"), ZoneOffset.UTC);

    @Test
    void UT_123_run_date_uses_vietnam_time(CapturedOutput out) {
        HetHanHoGiaDinhService service = mock(HetHanHoGiaDinhService.class);
        when(service.run(any())).thenReturn(new HetHanHoGiaDinhService.Result(1, 2));

        new HetHanHoGiaDinhJob(service, CLOCK).chay();

        verify(service).run(LocalDate.of(2027, 7, 1));
        assertThat(out.getOut()).contains("batch.het-han-ho ngayChay=2027-07-01 hoGiaDinh=1 thanhVien=2");
    }

    @Test
    void UT_124_db_error_is_logged_not_thrown(CapturedOutput out) {
        HetHanHoGiaDinhService service = mock(HetHanHoGiaDinhService.class);
        when(service.run(any())).thenThrow(new DataAccessResourceFailureException("db down"));

        assertThatCode(() -> new HetHanHoGiaDinhJob(service, CLOCK).chay()).doesNotThrowAnyException();

        assertThat(out.getOut()).contains("batch.het-han-ho.failed ngayChay=2027-07-01");
    }
}
