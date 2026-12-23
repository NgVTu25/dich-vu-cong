/* Tính hạn giải quyết theo ngày làm việc: bỏ thứ bảy, chủ nhật và ngày trong bảng NGAY_NGHI_LE. */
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

    public HanGiaiQuyetCalculator(NamedParameterJdbcTemplate jdbc) { this.jdbc = jdbc; }

    public LocalDate tinhHan(LocalDate ngayNop, int soNgayXuLy) {
        Set<LocalDate> ngayNghi = new HashSet<>(jdbc.queryForList(
                "SELECT NGAY_NGHI FROM NGAY_NGHI_LE WHERE NGAY_NGHI > :ngayNop", Map.of("ngayNop", ngayNop), LocalDate.class));
        return congNgayLamViec(ngayNop, soNgayXuLy, ngayNghi);
    }

    static LocalDate congNgayLamViec(LocalDate batDau, int soNgay, Set<LocalDate> ngayNghi) {
        LocalDate ngay = batDau;
        for (int daDem = 0; daDem < soNgay; ) {
            ngay = ngay.plusDays(1);
            boolean cuoiTuan = ngay.getDayOfWeek() == DayOfWeek.SATURDAY || ngay.getDayOfWeek() == DayOfWeek.SUNDAY;
            if (!cuoiTuan && !ngayNghi.contains(ngay)) daDem++;
        }
        return ngay;
    }
}
