/* Tính hạn giải quyết theo ngày làm việc, bỏ T7, CN và ngày nghỉ lễ TBL-005 (DD-API-CIT-007 bước 6, QA-10, QA-22). */
package vn.tthc.citizen.service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class HanGiaiQuyetCalculator {

    private final NamedParameterJdbcTemplate jdbc;

    public HanGiaiQuyetCalculator(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public LocalDate dueDate(LocalDate submittedDate, int processingDays) {
        if (processingDays <= 0) {
            return submittedDate;
        }
        int window = processingDays * 2 + 30;
        Set<LocalDate> holidays = new HashSet<>();
        LocalDate from = submittedDate.plusDays(1);
        while (true) {
            LocalDate to = from.plusDays(window - 1);
            holidays.addAll(jdbc.queryForList(
                    "SELECT NGAY_NGHI FROM NGAY_NGHI_LE WHERE NGAY_NGHI BETWEEN :fromDate AND :toDate",
                    Map.of("fromDate", from, "toDate", to), LocalDate.class));
            LocalDate due = addWorkingDays(submittedDate, processingDays, holidays);
            if (!due.isAfter(to)) {
                return due;
            }
            from = to.plusDays(1);
        }
    }

    public static LocalDate addWorkingDays(LocalDate start, int days, Set<LocalDate> holidays) {
        LocalDate d = start;
        int counted = 0;
        while (counted < days) {
            d = d.plusDays(1);
            boolean weekend = d.getDayOfWeek() == DayOfWeek.SATURDAY || d.getDayOfWeek() == DayOfWeek.SUNDAY;
            if (!weekend && !holidays.contains(d)) {
                counted++;
            }
        }
        return d;
    }
}
