/* DD-API-CIT-007 bước 6 – tính hạn theo ngày làm việc (UT-052). Test thuần, không cần Spring. */
package vn.tthc.citizen.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.Set;
import org.junit.jupiter.api.Test;

class HanGiaiQuyetCalculatorTest {

    static LocalDate d(String s) {
        return LocalDate.parse(s);
    }

    @Test
    void UT_052_add_working_days_skips_weekends_and_holidays() {
        assertThat(HanGiaiQuyetCalculator.addWorkingDays(d("2026-12-14"), 3, Set.of())).isEqualTo(d("2026-12-17"));
        assertThat(HanGiaiQuyetCalculator.addWorkingDays(d("2026-12-18"), 3, Set.of())).isEqualTo(d("2026-12-23"));
        assertThat(HanGiaiQuyetCalculator.addWorkingDays(d("2026-12-19"), 1, Set.of())).isEqualTo(d("2026-12-21"));
        assertThat(HanGiaiQuyetCalculator.addWorkingDays(d("2026-12-14"), 3, Set.of(d("2026-12-16"))))
                .isEqualTo(d("2026-12-18"));
        assertThat(HanGiaiQuyetCalculator.addWorkingDays(d("2026-12-16"), 0, Set.of())).isEqualTo(d("2026-12-16"));
    }
}
