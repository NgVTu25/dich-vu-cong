/* Đăng nhập và /toi của người dân trên PostgreSQL thật (UT-092..UT-095); đăng ký nằm ở DangKyApiTest. */
package vn.tthc.citizen.xacthuc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicLong;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.ObjectMapper;
import vn.tthc.citizen.config.TthcProperties;
import vn.tthc.citizen.taikhoan.NguoiDung;
import vn.tthc.citizen.taikhoan.TrangThaiNguoiDung;
import vn.tthc.citizen.taikhoan.VaiTro;
import vn.tthc.citizen.taikhoan.NguoiDungRepository;
import vn.tthc.citizen.test.PostgresTestcontainer;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestcontainer.class)
@ActiveProfiles("test")
class XacThucApiTest {

    private static final AtomicLong SEQ = new AtomicLong(System.nanoTime() % 1_000_000_000L);

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired ObjectMapper json;
    @Autowired TthcProperties props;
    @Autowired JwtService jwtService;
    @Autowired NguoiDungRepository users;
    @Autowired PasswordEncoder passwordEncoder;

    ResultActions postJson(String path, Object body) throws Exception {
        String content = body instanceof String raw ? raw : json.writeValueAsString(body);
        return mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(content));
    }

    ResultActions login(String tenDangNhap, String matKhau) throws Exception {
        return postJson("/api/xac-thuc/dang-nhap", Map.of("tenDangNhap", tenDangNhap, "matKhau", matKhau));
    }

    String pendingAccount() {
        String cccd = String.format("%012d", 800_000_000_000L + SEQ.incrementAndGet());
        NguoiDung nguoiDung = new NguoiDung(cccd, passwordEncoder.encode("Matkhau1"), "Người Chờ Duyệt", VaiTro.CITIZEN);
        nguoiDung.setSoCanCuocCongDan(cccd);
        nguoiDung.setTrangThai(TrangThaiNguoiDung.PENDING);
        users.saveAndFlush(nguoiDung);
        return cccd;
    }

    @Test
    void UT_095_activeAccount_logsIn_andGetsMe() throws Exception {
        String resp = login("001090000001", "Congdan@123")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token", notNullValue()))
                .andExpect(jsonPath("$.nguoiDung.vaiTro").value("CITIZEN"))
                .andExpect(jsonPath("$.nguoiDung.hoTen").value("Nguyễn Văn An"))
                .andReturn().getResponse().getContentAsString();
        String token = json.readTree(resp).get("token").asString();
        mvc.perform(get("/api/xac-thuc/toi").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tenDangNhap").value("001090000001"));
    }

    @Test
    void issuedToken_carriesNoPersonalData() throws Exception {
        String resp = login("001090000001", "Congdan@123").andReturn().getResponse().getContentAsString();
        String token = json.readTree(resp).get("token").asString();
        assertThat(jwtService.layBoGiaiMa().decode(token).getClaims())
                .containsKeys("sub", "role", "iss", "iat", "exp")
                .doesNotContainKeys("username", "name");
    }

    @Test
    void loginWrongPassword_returns401() throws Exception {
        login("001090000001", "sai-mat-khau")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Sai tên đăng nhập hoặc mật khẩu"));
    }

    @Test
    void loginBlankFields_returns400() throws Exception {
        postJson("/api/xac-thuc/dang-nhap", "{\"tenDangNhap\":\" \"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MSG-E006"))
                .andExpect(jsonPath("$.fields.tenDangNhap").value("Vui lòng nhập Tên đăng nhập."))
                .andExpect(jsonPath("$.fields.matKhau").value("Vui lòng nhập Mật khẩu."));
    }

    @Test
    void officerCannotLoginToCitizenPortal() throws Exception {
        login("canbo1", "Canbo@123").andExpect(status().isForbidden());
    }

    @Test
    void meRequiresToken() throws Exception {
        mvc.perform(get("/api/xac-thuc/toi")).andExpect(status().isUnauthorized());
    }

    @Test
    void UT_092_pendingAccount_cannotLogin() throws Exception {
        login(pendingAccount(), "Matkhau1")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("MSG-E017"))
                .andExpect(jsonPath("$.message").value("Tài khoản đang chờ cán bộ duyệt. Vui lòng thử lại sau."))
                .andExpect(jsonPath("$.token").doesNotExist());
    }

    @Test
    void UT_093_rejectedAccount_seesReason() throws Exception {
        String cccd = pendingAccount();
        jdbc.update("UPDATE NGUOI_DUNG SET TRANG_THAI = 'REJECTED', GHI_CHU_DUYET = 'Sai số CCCD' WHERE SO_CCCD = ?", cccd);
        login(cccd, "Matkhau1")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("MSG-E018"))
                .andExpect(jsonPath("$.message").value("Tài khoản đã bị từ chối. Lý do: Sai số CCCD"));
    }

    @Test
    void UT_094_pendingAccount_wrongPassword_doesNotRevealStatus() throws Exception {
        login(pendingAccount(), "Sai@12345")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Sai tên đăng nhập hoặc mật khẩu"))
                .andExpect(jsonPath("$.code").doesNotExist());
    }

    @Test
    void me_handSignedValidToken_returns200() throws Exception {
        me(token(props.jwt().secret(), Instant.now().plus(1, ChronoUnit.HOURS))).andExpect(status().isOk());
    }

    @Test
    void me_expiredToken_returns401() throws Exception {
        me(token(props.jwt().secret(), Instant.now().minus(1, ChronoUnit.HOURS))).andExpect(status().isUnauthorized());
    }

    @Test
    void me_tokenSignedWithOtherSecret_returns401() throws Exception {
        me(token("another-secret-0123456789-abcdefghij", Instant.now().plus(1, ChronoUnit.HOURS)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void me_tokenOfOtherPortal_sameSecret_returns401() throws Exception {
        var officer = new TthcProperties.Jwt(props.jwt().secret(), "officer-api", 60, 60);
        String token = new JwtService(new TthcProperties(officer, null, null))
                .phatHanh(users.findByTenDangNhap("001090000001").orElseThrow()).value();
        me(token).andExpect(status().isUnauthorized());
    }

    @Test
    void me_malformedToken_returns401() throws Exception {
        me("khong-phai-jwt").andExpect(status().isUnauthorized());
    }

    @Test
    void jwtService_requiresSecretOfAtLeast32Bytes() {
        assertThatThrownBy(() -> jwtService("x".repeat(31))).isInstanceOf(IllegalStateException.class);
        assertThatCode(() -> jwtService("x".repeat(32))).doesNotThrowAnyException();
    }

    private ResultActions me(String token) throws Exception {
        return mvc.perform(get("/api/xac-thuc/toi").header("Authorization", "Bearer " + token));
    }

    private String token(String secret, Instant expiresAt) {
        String id = jdbc.queryForObject(
                "SELECT ID FROM NGUOI_DUNG WHERE TEN_DANG_NHAP = '001090000001'", String.class);
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(props.jwt().issuer()).subject(id).claim(JwtService.CLAIM_ROLE, "CITIZEN")
                .issuedAt(expiresAt.minus(2, ChronoUnit.HOURS)).expiresAt(expiresAt)
                .build();
        var key = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        return NimbusJwtEncoder.withSecretKey(key).build()
                .encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }

    private static JwtService jwtService(String secret) {
        return new JwtService(new TthcProperties(new TthcProperties.Jwt(secret, "test", 1, 1), null, null));
    }

    private String activeAccount() {
        String tenDangNhap = "khoa-" + UUID.randomUUID();
        jdbc.update("INSERT INTO NGUOI_DUNG (ID, TEN_DANG_NHAP, MAT_KHAU_BAM, HO_TEN, VAI_TRO, NGUOI_TAO, NGUOI_SUA) "
                + "SELECT gen_random_uuid(), ?, ?, 'Người Thử Khóa', 'CITIZEN', ID, ID FROM NGUOI_DUNG WHERE TEN_DANG_NHAP = 'canbo1'",
                tenDangNhap, passwordEncoder.encode("Matkhau1"));
        return tenDangNhap;
    }

    @Test
    void loginLockedAfterFiveWrongPasswords_thenOpensAgain() throws Exception {
        String tenDangNhap = activeAccount();
        for (int i = 0; i < 4; i++) login(tenDangNhap, "sai-mat-khau").andExpect(status().isUnauthorized());
        login(tenDangNhap, "Matkhau1").andExpect(status().isOk()); // nhập đúng thì đếm lại từ đầu
        for (int i = 0; i < 5; i++) login(tenDangNhap, "sai-mat-khau").andExpect(status().isUnauthorized());
        login(tenDangNhap, "Matkhau1").andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("MSG-E037"))
                .andExpect(jsonPath("$.message").value("Đăng nhập sai quá nhiều lần. Vui lòng thử lại sau 15 phút."));

        jdbc.update("UPDATE NGUOI_DUNG SET KHOA_DANG_NHAP_DEN = now() WHERE TEN_DANG_NHAP = ?", tenDangNhap);
        login(tenDangNhap, "sai-mat-khau").andExpect(status().isUnauthorized());
        login(tenDangNhap, "Matkhau1").andExpect(status().isOk());
    }

    @Test
    void loginConcurrentWrongPasswords_onlyFiveAreChecked() throws Exception {
        String tenDangNhap = activeAccount();
        Callable<Integer> lanThu = () -> login(tenDangNhap, "sai-mat-khau").andReturn().getResponse().getStatus();
        List<Integer> maHttp = new ArrayList<>();
        try (var luong = Executors.newFixedThreadPool(10)) {
            for (var ketQua : luong.invokeAll(Collections.nCopies(20, lanThu))) maHttp.add(ketQua.get());
        }
        assertThat(maHttp).containsOnly(401, 429);
        assertThat(Collections.frequency(maHttp, 401)).isEqualTo(5);
    }
}
