/* Truy vấn TBL-001: tìm tài khoản, kiểm tra trùng email, cập nhật liên hệ và mật khẩu (DD-API-OFF-012, 013). */
package vn.tthc.officer.repo;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import vn.tthc.officer.domain.NguoiDung;
import vn.tthc.officer.domain.VaiTro;

@Repository
public class NguoiDungRepository {

    private static final String SELECT = """
            SELECT ID, TEN_DANG_NHAP, MAT_KHAU_BAM, HO_TEN, VAI_TRO, SO_CCCD, EMAIL, SO_DIEN_THOAI, DON_VI
              FROM NGUOI_DUNG
            """;

    private final NamedParameterJdbcTemplate jdbc;

    public NguoiDungRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<NguoiDung> findByUsername(String username) {
        return jdbc.query(SELECT + " WHERE TEN_DANG_NHAP = :username", Map.of("username", username),
                NguoiDungRepository::map).stream().findFirst();
    }

    public Optional<NguoiDung> findById(UUID id) {
        return jdbc.query(SELECT + " WHERE ID = :id", Map.of("id", id), NguoiDungRepository::map)
                .stream().findFirst();
    }

    public boolean emailUsedByOther(String email, UUID id) {
        return jdbc.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM NGUOI_DUNG WHERE lower(EMAIL) = lower(:email) AND ID <> :id)",
                Map.of("email", email, "id", id), Boolean.class);
    }

    public void updateContact(UUID id, String email, String phone) {
        jdbc.update("""
                UPDATE NGUOI_DUNG
                   SET EMAIL = :email, SO_DIEN_THOAI = :phone, NGAY_SUA = :now, NGUOI_SUA = :id
                 WHERE ID = :id""",
                Map.of("email", email, "phone", phone, "now", Timestamp.from(Instant.now()), "id", id));
    }

    public void updatePassword(UUID id, String passwordHash) {
        jdbc.update("""
                UPDATE NGUOI_DUNG
                   SET MAT_KHAU_BAM = :passwordHash, NGAY_SUA = :now, NGUOI_SUA = :id
                 WHERE ID = :id""",
                Map.of("passwordHash", passwordHash, "now", Timestamp.from(Instant.now()), "id", id));
    }

    private static NguoiDung map(ResultSet rs, int row) throws SQLException {
        return new NguoiDung(rs.getObject("ID", UUID.class), rs.getString("TEN_DANG_NHAP"),
                rs.getString("MAT_KHAU_BAM"), rs.getString("HO_TEN"), VaiTro.valueOf(rs.getString("VAI_TRO")),
                rs.getString("SO_CCCD"), rs.getString("EMAIL"), rs.getString("SO_DIEN_THOAI"),
                rs.getString("DON_VI"));
    }
}
