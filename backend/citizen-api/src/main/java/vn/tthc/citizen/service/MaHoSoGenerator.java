/* Sinh mã hồ sơ HS-yyyyMMdd-XXXXXX, số tăng trong ngày. Phải gọi trong transaction nộp để số được hoàn lại khi lỗi. */
package vn.tthc.citizen.service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class MaHoSoGenerator {

    private final NamedParameterJdbcTemplate jdbc;

    public MaHoSoGenerator(NamedParameterJdbcTemplate jdbc) { this.jdbc = jdbc; }

    public String sinhMa(LocalDate ngayNop, UUID idNguoiNop) {
        Integer soThuTu = jdbc.queryForObject("""
                INSERT INTO BO_DEM_MA_HO_SO (NGAY_CAP, SO_CUOI, NGAY_TAO, NGUOI_TAO, NGAY_SUA, NGUOI_SUA)
                VALUES (:ngayCap, 1, now(), :idNguoiNop, now(), :idNguoiNop)
                ON CONFLICT (NGAY_CAP) DO UPDATE
                   SET SO_CUOI = BO_DEM_MA_HO_SO.SO_CUOI + 1, NGAY_SUA = now(), NGUOI_SUA = :idNguoiNop
                RETURNING SO_CUOI""", Map.of("ngayCap", ngayNop, "idNguoiNop", idNguoiNop), Integer.class);
        return "HS-%s-%06d".formatted(ngayNop.format(DateTimeFormatter.BASIC_ISO_DATE), soThuTu);
    }
}
