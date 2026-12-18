/*
 * Sinh mã hồ sơ HS-YYYYMMDD-XXXXXX, số tăng trong ngày (QA-09, DD-API-CIT-007 SQL-03). Phải gọi trong transaction
 * nộp hồ sơ để số đếm được hoàn lại khi nộp lỗi.
 */
package vn.tthc.citizen.service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class MaHoSoGenerator {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyyMMdd");

    private static final String NEXT_NO = """
            INSERT INTO BO_DEM_MA_HO_SO (NGAY_CAP, SO_CUOI, NGAY_TAO, NGUOI_TAO, NGAY_SUA, NGUOI_SUA)
            VALUES (:codeDate, 1, now(), :userId, now(), :userId)
            ON CONFLICT (NGAY_CAP) DO UPDATE
               SET SO_CUOI = BO_DEM_MA_HO_SO.SO_CUOI + 1, NGAY_SUA = now(), NGUOI_SUA = :userId
            RETURNING SO_CUOI
            """;

    private final NamedParameterJdbcTemplate jdbc;

    public MaHoSoGenerator(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public String next(LocalDate day, UUID userId) {
        Integer no = jdbc.queryForObject(NEXT_NO, Map.of("codeDate", day, "userId", userId), Integer.class);
        return "HS-" + day.format(DAY) + "-" + String.format("%06d", no);
    }
}
