/** Phát hành và kiểm tra JWT ký bằng HMAC-SHA256 cho phân hệ cán bộ. */
package vn.tthc.officer.xacthuc;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.stereotype.Component;
import vn.tthc.officer.config.TthcProperties;
import vn.tthc.officer.taikhoan.NguoiDung;

@Component
public class JwtService {

    public static final String CLAIM_ROLE = "role";
    public static final String CLAIM_USERNAME = "username";
    public static final String CLAIM_NAME = "name";

    private final JwtEncoder encoder;
    private final NimbusJwtDecoder decoder;
    private final TthcProperties.Jwt props;

    public JwtService(TthcProperties properties) {
        this.props = properties.jwt();
        byte[] secret = props.secret().getBytes(StandardCharsets.UTF_8);
        if (secret.length < 32) {
            throw new IllegalStateException("tthc.jwt.secret phải dài ít nhất 32 byte cho HS256");
        }
        SecretKey key = new SecretKeySpec(secret, "HmacSHA256");
        this.encoder = NimbusJwtEncoder.withSecretKey(key).build();
        this.decoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
        this.decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(props.issuer()));
    }

    public IssuedToken phatHanh(NguoiDung nguoiDung) {
        Instant now = Instant.now();
        Instant expiresAt = now.plus(Duration.ofMinutes(props.ttlMinutes()));
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(props.issuer()).issuedAt(now).expiresAt(expiresAt)
                .subject(nguoiDung.getMaNguoiDung().toString())
                .claim(CLAIM_USERNAME, nguoiDung.getTenDangNhap())
                .claim(CLAIM_ROLE, nguoiDung.getVaiTro().name())
                .claim(CLAIM_NAME, nguoiDung.getHoTen())
                .build();
        String token = encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
        return new IssuedToken(token, expiresAt);
    }

    public JwtDecoder layBoGiaiMa() { return decoder; }

    public record IssuedToken(String value, Instant expiresAt) {}
}
