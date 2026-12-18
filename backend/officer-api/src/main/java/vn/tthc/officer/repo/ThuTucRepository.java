/* Truy vấn TBL-008: danh sách thủ tục và thủ tục theo mã. */
package vn.tthc.officer.repo;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import vn.tthc.officer.domain.ThuTuc;

@Repository
public class ThuTucRepository {

    private static final String SELECT = """
            SELECT ID, MA_THU_TUC, TEN_THU_TUC, LINH_VUC, CO_QUAN_GIAI_QUYET, SO_NGAY_XU_LY, LE_PHI,
                   CAN_CU_PHAP_LY, MO_TA, PHIEN_BAN, GIAY_TO_YEU_CAU, BIEU_MAU_JSON
              FROM THU_TUC
            """;

    private final NamedParameterJdbcTemplate jdbc;

    public ThuTucRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<ThuTuc> findAll() {
        return jdbc.query(SELECT, ThuTucRepository::map);
    }

    public Optional<ThuTuc> findByCode(String code) {
        return jdbc.query(SELECT + " WHERE MA_THU_TUC = :code", Map.of("code", code), ThuTucRepository::map)
                .stream().findFirst();
    }

    private static ThuTuc map(ResultSet rs, int row) throws SQLException {
        return new ThuTuc(rs.getObject("ID", UUID.class), rs.getString("MA_THU_TUC"), rs.getString("TEN_THU_TUC"),
                rs.getString("LINH_VUC"), rs.getString("CO_QUAN_GIAI_QUYET"), rs.getInt("SO_NGAY_XU_LY"),
                rs.getString("LE_PHI"), rs.getString("CAN_CU_PHAP_LY"), rs.getString("MO_TA"),
                rs.getInt("PHIEN_BAN"), rs.getString("GIAY_TO_YEU_CAU"), rs.getString("BIEU_MAU_JSON"));
    }
}
