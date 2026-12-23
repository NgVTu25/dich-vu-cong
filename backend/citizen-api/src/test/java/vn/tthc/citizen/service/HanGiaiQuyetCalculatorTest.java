/* Tính hạn theo ngày làm việc (UT-052). Test thuần, không cần Spring. */
package vn.tthc.citizen.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.Set;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class HanGiaiQuyetCalculatorTest {

    @ParameterizedTest
    @CsvSource({
            "2026-12-14, 3, , 2026-12-17",
            "2026-12-18, 3, , 2026-12-23",
            "2026-12-19, 1, , 2026-12-21",
            "2026-12-14, 3, 2026-12-16, 2026-12-18",
            "2026-12-16, 0, , 2026-12-16"})
    void UT_052_workingDays_skipWeekendsAndHolidays(LocalDate batDau, int soNgay, LocalDate ngayNghi, LocalDate mongDoi) {
        Set<LocalDate> danhSachNghi = ngayNghi == null ? Set.of() : Set.of(ngayNghi);
        assertThat(HanGiaiQuyetCalculator.congNgayLamViec(batDau, soNgay, danhSachNghi)).isEqualTo(mongDoi);
    }
}
