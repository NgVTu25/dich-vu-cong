/* DD-API-OFF-012, 013 – cập nhật Email/SĐT và đổi mật khẩu cán bộ (UT-147..UT-149). */
package vn.tthc.officer.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;
import vn.tthc.officer.repo.NguoiDungRepository;
import vn.tthc.officer.security.JwtService;
import vn.tthc.officer.test.Fixtures;
import vn.tthc.officer.test.PostgresTestcontainer;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestcontainer.class)
@ActiveProfiles("test")
class TaiKhoanCaNhanApiTest {

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired ObjectMapper json;
    @Autowired JwtService jwt;
    @Autowired NguoiDungRepository users;

    record UserSnap(String email, String phone, String passwordHash) {}

    UserSnap snapshot;

    @BeforeEach
    void captureSnapshot() {
        snapshot = jdbc.queryForObject(
                "SELECT EMAIL, SO_DIEN_THOAI, MAT_KHAU_BAM FROM NGUOI_DUNG WHERE TEN_DANG_NHAP = 'canbo1'",
                (rs, i) -> new UserSnap(rs.getString("EMAIL"), rs.getString("SO_DIEN_THOAI"), rs.getString("MAT_KHAU_BAM")));
    }

    @AfterEach
    void restoreOfficer() {
        if (snapshot != null) {
            jdbc.update("""
                    UPDATE NGUOI_DUNG
                       SET EMAIL = ?, SO_DIEN_THOAI = ?, MAT_KHAU_BAM = ?
                     WHERE TEN_DANG_NHAP = 'canbo1'""",
                    snapshot.email(), snapshot.phone(), snapshot.passwordHash());
        }
    }

    @Test
    void loginBlankFields_returns400() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\" \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MSG-E006"))
                .andExpect(jsonPath("$.fields.username").value("Vui lòng nhập Tên đăng nhập."))
                .andExpect(jsonPath("$.fields.password").value("Vui lòng nhập Mật khẩu."));
    }

    @Test
    void UT_147_officer_update_profile_succeeds() throws Exception {
        String token = Fixtures.officerToken(mvc, json);
        mvc.perform(put("/api/auth/me").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"CanBo1.Moi@Example.vn\",\"phone\":\"0911223344\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("canbo1.moi@example.vn"))
                .andExpect(jsonPath("$.phone").value("0911223344"));
    }

    @Test
    void UT_148_officer_update_profile_validation_and_duplicate_email() throws Exception {
        String token = Fixtures.officerToken(mvc, json);
        mvc.perform(put("/api/auth/me").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"\",\"phone\":\"09123\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MSG-E006"))
                .andExpect(jsonPath("$.fields.email").exists())
                .andExpect(jsonPath("$.fields.phone").exists());

        mvc.perform(put("/api/auth/me").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"nguyen.van.an@example.vn\",\"phone\":\"0911223344\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MSG-E022"));
    }

    @Test
    void UT_149_officer_change_password_and_auth_check() throws Exception {
        String token = Fixtures.officerToken(mvc, json);

        mvc.perform(put("/api/auth/me/password").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"Sai@1234\",\"newPassword\":\"CanboMoi@9\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.currentPassword").value("Mật khẩu hiện tại không đúng."));

        mvc.perform(put("/api/auth/me/password").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"Canbo@123\",\"newPassword\":\"Canbo@123\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.newPassword").value("Mật khẩu mới không được trùng mật khẩu hiện tại."));

        mvc.perform(put("/api/auth/me/password").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"Canbo@123\",\"newPassword\":\"CanboMoi@9\"}"))
                .andExpect(status().isNoContent());

        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"canbo1\",\"password\":\"Canbo@123\"}"))
                .andExpect(status().isUnauthorized());

        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"canbo1\",\"password\":\"CanboMoi@9\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty());

        String citizenToken = Fixtures.citizenToken(jwt, users);
        mvc.perform(put("/api/auth/me").header("Authorization", citizenToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"x@y.vn\",\"phone\":\"0911223344\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(put("/api/auth/me")).andExpect(status().isUnauthorized());
    }
}
