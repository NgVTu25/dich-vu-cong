/** Kiểm thử tích hợp API đăng nhập và /api/xac-thuc/toi trên officer-api (PostgreSQL thật). */
package vn.tthc.officer.web;

import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.ObjectMapper;
import vn.tthc.officer.config.TthcProperties;
import vn.tthc.officer.repo.NguoiDungRepository;
import vn.tthc.officer.security.JwtService;
import vn.tthc.officer.test.PostgresTestcontainer;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestcontainer.class)
@ActiveProfiles("test")
class XacThucApiTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired TthcProperties props;
    @Autowired JdbcTemplate jdbc;
    @Autowired NguoiDungRepository nguoiDungRepository;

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
        var jwt = new TthcProperties.Jwt(props.jwt().secret(), "citizen-api", 60);
        String token = new JwtService(new TthcProperties(jwt, null, null, null))
                .phatHanh(nguoiDungRepository.findByTenDangNhap("canbo1").orElseThrow()).value();
        mvc.perform(get("/api/xac-thuc/toi").header("Authorization", "Bearer " + token)).andExpect(status().isUnauthorized());
    }
}
