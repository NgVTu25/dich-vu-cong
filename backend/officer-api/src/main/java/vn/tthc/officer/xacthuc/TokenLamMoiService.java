/** Token làm mới (refresh token): phát hành, đổi mới sau mỗi lần dùng và thu hồi. */
package vn.tthc.officer.xacthuc;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import vn.tthc.officer.config.TthcProperties;
import vn.tthc.officer.xacthuc.JwtService.IssuedToken;

@Service
public class TokenLamMoiService {

    private static final Logger log = LoggerFactory.getLogger(TokenLamMoiService.class);

    private final NamedParameterJdbcTemplate jdbc;
    private final Duration thoiHan;
    private final SecureRandom random = new SecureRandom();

    public TokenLamMoiService(NamedParameterJdbcTemplate jdbc, TthcProperties props) {
        this.jdbc = jdbc;
        this.thoiHan = Duration.ofMinutes(props.jwt().refreshTtlMinutes());
    }

    /** tokenMoi là null khi token vừa được một request khác đổi: chỉ cấp lại access token. */
    public record KetQuaDoi(UUID maNguoiDung, IssuedToken tokenMoi) {}

    /** Rỗng khi tài khoản vừa bị khóa hoặc đổi mật khẩu sau lúc kiểm tra matKhauBam. */
    public Optional<IssuedToken> phatHanh(UUID maNguoiDung, String matKhauBam) {
        jdbc.update("DELETE FROM PHIEN_DANG_NHAP WHERE ID_NGUOI_DUNG = :maNguoiDung AND HET_HAN_LUC <= now()",
                Map.of("maNguoiDung", maNguoiDung));
        IssuedToken token = new IssuedToken(sinhToken(), Instant.now().plus(thoiHan));
        // FOR SHARE chờ giao dịch khóa hoặc đặt lại mật khẩu đang chạy rồi mới xét điều kiện.
        int soDong = jdbc.update("""
                INSERT INTO PHIEN_DANG_NHAP (ID, ID_NGUOI_DUNG, MA_BAM, HET_HAN_LUC, NGUOI_TAO, NGUOI_SUA)
                SELECT :id, ID, :maBam, :hetHanLuc, ID, ID
                  FROM NGUOI_DUNG
                 WHERE ID = :maNguoiDung AND TRANG_THAI = 'ACTIVE' AND MAT_KHAU_BAM = :matKhauBam
                   FOR SHARE""",
                Map.of("id", UUID.randomUUID(), "maNguoiDung", maNguoiDung, "maBam", bam(token.value()),
                        "hetHanLuc", Timestamp.from(token.expiresAt()), "matKhauBam", matKhauBam));
        return soDong == 0 ? Optional.empty() : Optional.of(token);
    }

    /** Phiên hết hạn sau thời hạn tính từ lúc đăng nhập, đổi token không kéo dài phiên. Rỗng khi token không dùng được. */
    public Optional<KetQuaDoi> doi(String token) {
        String tokenMoi = sinhToken();
        Map<String, Object> thamSo = Map.of("maBam", bam(token), "maBamMoi", bam(tokenMoi));
        // Điều kiện MA_BAM = :maBam bảo đảm hai request cùng lúc chỉ có một request đổi được token.
        List<KetQuaDoi> daDoi = jdbc.query("""
                UPDATE PHIEN_DANG_NHAP SET MA_BAM_TRUOC = MA_BAM, MA_BAM = :maBamMoi, NGAY_SUA = now()
                 WHERE MA_BAM = :maBam AND HET_HAN_LUC > now()
                RETURNING ID_NGUOI_DUNG, HET_HAN_LUC""", thamSo, (rs, i) -> new KetQuaDoi(
                rs.getObject("id_nguoi_dung", UUID.class),
                new IssuedToken(tokenMoi, rs.getTimestamp("het_han_luc").toInstant())));
        if (daDoi.isEmpty()) {
            // Nhiều request của một trang cùng gửi token cũ trong 30 giây là bình thường.
            daDoi = jdbc.query("""
                    SELECT ID_NGUOI_DUNG FROM PHIEN_DANG_NHAP
                     WHERE MA_BAM_TRUOC = :maBam AND HET_HAN_LUC > now() AND NGAY_SUA > now() - INTERVAL '30 seconds'""",
                    thamSo, (rs, i) -> new KetQuaDoi(rs.getObject("id_nguoi_dung", UUID.class), null));
        }
        if (daDoi.isEmpty() && jdbc.update("DELETE FROM PHIEN_DANG_NHAP WHERE MA_BAM_TRUOC = :maBam", thamSo) > 0) {
            log.warn("session.revoked reason=refresh_token_reused"); // token cũ bị dùng lại: có thể đã bị đánh cắp
        }
        return daDoi.stream().findFirst();
    }

    public void thuHoi(String token) {
        jdbc.update("DELETE FROM PHIEN_DANG_NHAP WHERE MA_BAM = :maBam OR MA_BAM_TRUOC = :maBam", Map.of("maBam", bam(token)));
    }

    /** Đổi mật khẩu: mọi thiết bị phải đăng nhập lại. */
    public void thuHoiTatCa(UUID maNguoiDung) {
        jdbc.update("DELETE FROM PHIEN_DANG_NHAP WHERE ID_NGUOI_DUNG = :maNguoiDung", Map.of("maNguoiDung", maNguoiDung));
    }

    private String sinhToken() {
        byte[] ngauNhien = new byte[32];
        random.nextBytes(ngauNhien);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(ngauNhien);
    }

    private static String bam(String token) {
        try {
            byte[] duLieu = (token == null ? "" : token).getBytes(StandardCharsets.UTF_8);
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(duLieu));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
