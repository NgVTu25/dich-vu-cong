/** Kiểm thử tích hợp API đăng nhập và /api/xac-thuc/toi trên officer-api (PostgreSQL thật). */
package vn.tthc.officer.xacthuc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.ObjectMapper;
import vn.tthc.officer.config.TthcProperties;
import vn.tthc.officer.taikhoan.NguoiDungRepository;
import vn.tthc.officer.test.PostgresTestcontainer;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestcontainer.class)
@ActiveProfiles("test")
class XacThucApiTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired TthcProperties props;
    @Autowired JwtService jwtService;
    @Autowired JdbcTemplate jdbc;
    @Autowired NguoiDungRepository nguoiDungRepository;
    @Autowired PasswordEncoder passwordEncoder;

    private ResultActions dangNhap(String tenDangNhap, String matKhau) throws Exception {
        return mvc.perform(post("/api/xac-thuc/dang-nhap").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("tenDangNhap", tenDangNhap, "matKhau", matKhau))));
    }

    @Test
    void canBoDangNhapThanhCong_vaLayThongTinCaNhan() throws Exception {
        String resp = dangNhap("canbo1", "Canbo@123")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token", notNullValue()))
                .andExpect(jsonPath("$.nguoiDung.vaiTro").value("OFFICER"))
                .andExpect(jsonPath("$.nguoiDung.hoTen").value("Lê Văn Cường"))
                .andExpect(jsonPath("$.nguoiDung.donVi").value("Công an phường Ba Đình"))
                .andReturn().getResponse().getContentAsString();
        String token = json.readTree(resp).get("token").asString();
        mvc.perform(get("/api/xac-thuc/toi").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tenDangNhap").value("canbo1"));
    }

    @Test
    void tokenPhatHanh_khongChuaDuLieuCaNhan() throws Exception {
        String resp = dangNhap("canbo1", "Canbo@123").andReturn().getResponse().getContentAsString();
        String token = json.readTree(resp).get("token").asString();
        assertThat(jwtService.layBoGiaiMa().decode(token).getClaims())
                .containsKeys("sub", "role", "iss", "iat", "exp")
                .doesNotContainKeys("username", "name");
    }

    @Test
    void adminDangNhapThanhCong() throws Exception {
        dangNhap("admin", "Admin@123")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token", notNullValue()))
                .andExpect(jsonPath("$.nguoiDung.vaiTro").value("ADMIN"));
    }

    @Test
    void dangNhapSaiMatKhau_traVe401() throws Exception {
        dangNhap("canbo1", "sai-mat-khau")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Sai tên đăng nhập hoặc mật khẩu"));
        dangNhap("khong-ton-tai", "sai-mat-khau").andExpect(status().isUnauthorized());
    }

    @Test
    void dangNhapBoTrongTruong_traVe400() throws Exception {
        mvc.perform(post("/api/xac-thuc/dang-nhap").contentType(MediaType.APPLICATION_JSON).content("{\"tenDangNhap\":\" \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MSG-E006"))
                .andExpect(jsonPath("$.fields.tenDangNhap").value("Vui lòng nhập Tên đăng nhập."))
                .andExpect(jsonPath("$.fields.matKhau").value("Vui lòng nhập Mật khẩu."));
    }

    @Test
    void congDanKhongDangNhapDuocVaoCongCanBo() throws Exception {
        dangNhap("001090000001", "Congdan@123").andExpect(status().isForbidden());
    }

    @Test
    void canBoKhongConHoatDong_traVe403_saiMatKhauVanTraVe401() throws Exception {
        for (String trangThai : new String[] {"PENDING", "REJECTED"}) {
            doiTrangThaiCanBo(trangThai);
            try {
                dangNhap("canbo1", "Canbo@123")
                        .andExpect(status().isForbidden())
                        .andExpect(jsonPath("$.message").value("Tài khoản không hoạt động"))
                        .andExpect(jsonPath("$.token").doesNotExist());
                dangNhap("canbo1", "sai-mat-khau").andExpect(status().isUnauthorized());
            } finally {
                doiTrangThaiCanBo("ACTIVE");
            }
        }
    }

    private void doiTrangThaiCanBo(String trangThai) {
        jdbc.update("UPDATE NGUOI_DUNG SET TRANG_THAI = ?, GHI_CHU_DUYET = 'Nghỉ việc' WHERE TEN_DANG_NHAP = 'canbo1'", trangThai);
    }

    @Test
    void goiThongTinCaNhanKhongCoToken_traVe401() throws Exception {
        mvc.perform(get("/api/xac-thuc/toi")).andExpect(status().isUnauthorized());
    }

    @Test
    void tokenCuaPhanHeKhac_cungKhoa_traVe401() throws Exception {
        var jwt = new TthcProperties.Jwt(props.jwt().secret(), "citizen-api", 60, 60);
        String token = new JwtService(new TthcProperties(jwt, null, null))
                .phatHanh(nguoiDungRepository.findByTenDangNhap("canbo1").orElseThrow()).value();
        mvc.perform(get("/api/xac-thuc/toi").header("Authorization", "Bearer " + token)).andExpect(status().isUnauthorized());
    }

    private String taoTaiKhoan() {
        String tenDangNhap = "khoa-" + UUID.randomUUID();
        jdbc.update("INSERT INTO NGUOI_DUNG (ID, TEN_DANG_NHAP, MAT_KHAU_BAM, HO_TEN, VAI_TRO, NGUOI_TAO, NGUOI_SUA) "
                + "SELECT gen_random_uuid(), ?, ?, 'Người Thử Khóa', 'OFFICER', ID, ID FROM NGUOI_DUNG WHERE TEN_DANG_NHAP = 'canbo1'",
                tenDangNhap, passwordEncoder.encode("Matkhau1"));
        return tenDangNhap;
    }

    @Test
    void saiMatKhau5Lan_biKhoaTam_hetHanThiDangNhapDuoc() throws Exception {
        String tenDangNhap = taoTaiKhoan();
        for (int i = 0; i < 4; i++) dangNhap(tenDangNhap, "sai-mat-khau").andExpect(status().isUnauthorized());
        dangNhap(tenDangNhap, "Matkhau1").andExpect(status().isOk()); // nhập đúng thì đếm lại từ đầu
        for (int i = 0; i < 5; i++) dangNhap(tenDangNhap, "sai-mat-khau").andExpect(status().isUnauthorized());
        dangNhap(tenDangNhap, "Matkhau1").andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("MSG-E037"))
                .andExpect(jsonPath("$.message").value("Đăng nhập sai quá nhiều lần. Vui lòng thử lại sau 15 phút."));

        jdbc.update("UPDATE NGUOI_DUNG SET KHOA_DANG_NHAP_DEN = now() WHERE TEN_DANG_NHAP = ?", tenDangNhap);
        dangNhap(tenDangNhap, "sai-mat-khau").andExpect(status().isUnauthorized());
        dangNhap(tenDangNhap, "Matkhau1").andExpect(status().isOk());
    }

    @Test
    void saiMatKhauCungLuc_chiThuDuoc5Lan() throws Exception {
        String tenDangNhap = taoTaiKhoan();
        Callable<Integer> lanThu = () -> dangNhap(tenDangNhap, "sai-mat-khau").andReturn().getResponse().getStatus();
        List<Integer> maHttp = new ArrayList<>();
        try (var luong = Executors.newFixedThreadPool(10)) {
            for (var ketQua : luong.invokeAll(Collections.nCopies(20, lanThu))) maHttp.add(ketQua.get());
        }
        assertThat(maHttp).containsOnly(401, 429);
        assertThat(Collections.frequency(maHttp, 401)).isEqualTo(5);
    }
}
