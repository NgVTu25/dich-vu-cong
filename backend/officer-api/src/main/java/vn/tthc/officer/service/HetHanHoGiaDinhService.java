/*
 * BAT-CM-001: hết hiệu lực hộ gia đình và thành viên hộ quá hạn (F-CM-002, DD-BAT-CM-001). SQL-01 phải chạy trước
 * SQL-02 vì chọn theo hộ còn ACTIVE.
 */
package vn.tthc.officer.service;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class HetHanHoGiaDinhService {

    private static final String SQL_THANH_VIEN_CUA_HO_HET_HAN = """
            UPDATE THANH_VIEN_HO tv
               SET DANG_CU_TRU = FALSE,
                   NGAY_ROI_HO = COALESCE(tv.NGAY_ROI_HO, tv.HIEU_LUC_DEN, h.HIEU_LUC_DEN),
                   NGAY_SUA = :now, NGUOI_SUA = :nguoiSua
              FROM HO_GIA_DINH h
             WHERE h.ID = tv.ID_HO_GIA_DINH
               AND tv.DANG_CU_TRU = TRUE
               AND h.TRANG_THAI = 'ACTIVE'
               AND h.HIEU_LUC_DEN < :ngayChay""";

    private static final String SQL_HO_HET_HAN = """
            UPDATE HO_GIA_DINH
               SET TRANG_THAI = 'INACTIVE', NGAY_SUA = :now, NGUOI_SUA = :nguoiSua
             WHERE TRANG_THAI = 'ACTIVE'
               AND HIEU_LUC_DEN < :ngayChay""";

    private static final String SQL_THANH_VIEN_HET_HAN = """
            UPDATE THANH_VIEN_HO
               SET DANG_CU_TRU = FALSE,
                   NGAY_ROI_HO = COALESCE(NGAY_ROI_HO, HIEU_LUC_DEN),
                   NGAY_SUA = :now, NGUOI_SUA = :nguoiSua
             WHERE DANG_CU_TRU = TRUE
               AND HIEU_LUC_DEN < :ngayChay""";

    private final NamedParameterJdbcTemplate jdbc;
    private final Clock clock;
    private final UUID nguoiSua;

    public HetHanHoGiaDinhService(NamedParameterJdbcTemplate jdbc, Clock clock,
            @Value("${tthc.batch.het-han-ho.nguoi-sua:251443e3-c1c9-439a-9581-b21f6bfdaf10}") UUID nguoiSua) {
        this.jdbc = jdbc;
        this.clock = clock;
        this.nguoiSua = nguoiSua;
    }

    public record Result(int hoGiaDinh, int thanhVien) {}

    @Transactional(timeout = 300)
    public Result run(LocalDate ngayChay) {
        Map<String, Object> p = Map.of("now", Timestamp.from(clock.instant()), "nguoiSua", nguoiSua, "ngayChay", ngayChay);
        int thanhVienCuaHo = jdbc.update(SQL_THANH_VIEN_CUA_HO_HET_HAN, p);
        int hoGiaDinh = jdbc.update(SQL_HO_HET_HAN, p);
        int thanhVien = jdbc.update(SQL_THANH_VIEN_HET_HAN, p);
        return new Result(hoGiaDinh, thanhVienCuaHo + thanhVien);
    }
}
