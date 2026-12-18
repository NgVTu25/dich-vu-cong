/* DD-API-CIT-012, 013 – cập nhật Email/SĐT và đổi mật khẩu người dân (UT-144..UT-146). */
package vn.tthc.citizen.web;

import static org.assertj.core.api.Assertions.assertThat;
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
import vn.tthc.citizen.test.PostgresTestcontainer;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestcontainer.class)
@ActiveProfiles("test")
class TaiKhoanCaNhanApiTest {

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired ObjectMapper json;

    record UserSnap(String email, String phone, String passwordHash) {}

    UserSnap snapshot;

    @BeforeEach
    void captureSnapshot() {
        snapshot = jdbc.queryForObject(
                "SELECT EMAIL, SO_DIEN_THOAI, MAT_KHAU_BAM FROM NGUOI_DUNG WHERE TEN_DANG_NHAP = '001090000001'",
                (rs, i) -> new UserSnap(rs.getString("EMAIL"), rs.getString("SO_DIEN_THOAI"), rs.getString("MAT_KHAU_BAM")));
    }

    @AfterEach
    void restoreSampleUser() {
        if (snapshot != null) {
            jdbc.update("""
                    UPDATE NGUOI_DUNG
                       SET EMAIL = ?, SO_DIEN_THOAI = ?, MAT_KHAU_BAM = ?
                     WHERE TEN_DANG_NHAP = '001090000001'""",
                    snapshot.email(), snapshot.phone(), snapshot.passwordHash());
        }
    }

    String citizenToken(String password) throws Exception {
        String body = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"001090000001\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return "Bearer " + json.readTree(body).get("accessToken").asString();
    }

    @Test
    void UT_144_update_profile_succeeds_without_modifying_cong_dan() throws Exception {
        String token = citizenToken("Congdan@123");
        String oldCongDanPhone = jdbc.queryForObject(
                "SELECT SO_DIEN_THOAI FROM CONG_DAN WHERE SO_CCCD = '001090000001'", String.class);

        mvc.perform(put("/api/auth/me").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"  Moi@Example.VN \",\"phone\":\" 0987654321 \"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("moi@example.vn"))
                .andExpect(jsonPath("$.phone").value("0987654321"));

        String newCongDanPhone = jdbc.queryForObject(
                "SELECT SO_DIEN_THOAI FROM CONG_DAN WHERE SO_CCCD = '001090000001'", String.class);
        assertThat(newCongDanPhone).isEqualTo(oldCongDanPhone);

        mvc.perform(put("/api/auth/me").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"moi@example.vn\",\"phone\":\"0987654321\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void UT_145_update_profile_validation_and_duplicate_email() throws Exception {
        String token = citizenToken("Congdan@123");
        mvc.perform(put("/api/auth/me").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"sai\",\"phone\":\"123\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MSG-E006"))
                .andExpect(jsonPath("$.fields.email").exists())
                .andExpect(jsonPath("$.fields.phone").exists());

        mvc.perform(put("/api/auth/me").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"tran.thi.binh@example.vn\",\"phone\":\"0987654321\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MSG-E022"));
    }

    @Test
    void UT_146_change_password_and_relogin() throws Exception {
        String token = citizenToken("Congdan@123");

        mvc.perform(put("/api/auth/me/password").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"SaiMatKhau@1\",\"newPassword\":\"MatKhauMoi@9\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MSG-E006"))
                .andExpect(jsonPath("$.fields.currentPassword").value("Mật khẩu hiện tại không đúng."));

        mvc.perform(put("/api/auth/me/password").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"Congdan@123\",\"newPassword\":\"yeu\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.newPassword").exists());

        mvc.perform(put("/api/auth/me/password").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"Congdan@123\",\"newPassword\":\"Congdan@123\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.newPassword").value("Mật khẩu mới không được trùng mật khẩu hiện tại."));

        mvc.perform(put("/api/auth/me/password").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"Congdan@123\",\"newPassword\":\"MatKhauMoi@9\"}"))
                .andExpect(status().isNoContent());

        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"001090000001\",\"password\":\"Congdan@123\"}"))
                .andExpect(status().isUnauthorized());

        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"001090000001\",\"password\":\"MatKhauMoi@9\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty());
    }
}
