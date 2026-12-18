/* Kiểm thử tích hợp API đăng nhập/đăng ký của phân hệ người dân, chạy trên PostgreSQL thật (Testcontainers). */
package vn.tthc.citizen.web;

import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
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
import vn.tthc.citizen.test.TestAccounts;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestcontainer.class)
@ActiveProfiles("test")
class XacThucControllerTest {

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired ObjectMapper json;

    @Test
    @DisplayName("Người dân đăng nhập đúng mật khẩu nhận được JWT và thông tin tài khoản")
    void loginSuccess() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"001090000001\",\"password\":\"Congdan@123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken", notNullValue()))
                .andExpect(jsonPath("$.user.role").value("CITIZEN"))
                .andExpect(jsonPath("$.user.fullName").value("Nguyễn Văn An"));
    }

    @Test
    @DisplayName("Sai mật khẩu trả về 401")
    void loginWrongPassword() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"001090000001\",\"password\":\"sai-mat-khau\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Sai tên đăng nhập hoặc mật khẩu"));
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
    @DisplayName("Tài khoản cán bộ không đăng nhập được vào cổng người dân (403)")
    void officerCannotLoginToCitizenPortal() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"canbo1\",\"password\":\"Canbo@123\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Gọi /me không có token trả về 401")
    void meRequiresToken() throws Exception {
        mvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
    }

    static String login(String username, String password) {
        return "{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}";
    }

    @Test
    void UT_092_pendingAccount_cannotLogin() throws Exception {
        TestAccounts.register(mvc, "079199100001");
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(login("079199100001", TestAccounts.PASSWORD)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("MSG-E017"))
                .andExpect(jsonPath("$.message").value("Tài khoản đang chờ cán bộ duyệt. Vui lòng thử lại sau."))
                .andExpect(jsonPath("$.accessToken").doesNotExist());
    }

    @Test
    void UT_093_rejectedAccount_seesReason() throws Exception {
        TestAccounts.register(mvc, "079199100002");
        jdbc.update("UPDATE NGUOI_DUNG SET TRANG_THAI = 'REJECTED', GHI_CHU_DUYET = 'Sai số CCCD' WHERE SO_CCCD = ?",
                "079199100002");
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(login("079199100002", TestAccounts.PASSWORD)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("MSG-E018"))
                .andExpect(jsonPath("$.message").value("Tài khoản đã bị từ chối. Lý do: Sai số CCCD"));
    }

    @Test
    void UT_094_pendingAccount_wrongPassword_doesNotRevealStatus() throws Exception {
        TestAccounts.register(mvc, "079199100003");
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(login("079199100003", "Sai@12345")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Sai tên đăng nhập hoặc mật khẩu"))
                .andExpect(jsonPath("$.code").doesNotExist());
    }

    @Test
    void UT_095_activeAccount_logsIn() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(login("001090000001", TestAccounts.PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken", notNullValue()));
    }

    @Test
    void UT_106_approvedAccount_logsIn() throws Exception {
        TestAccounts.register(mvc, "079199100004");
        jdbc.update("UPDATE NGUOI_DUNG SET TRANG_THAI = 'ACTIVE', ID_NGUOI_DUYET = 'd1b9f3d3-b7b9-4883-aa37-9a6aef14d0df', "
                + "NGAY_DUYET = now() WHERE TEN_DANG_NHAP = '079199100004'");
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(login("079199100004", TestAccounts.PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken", notNullValue()));
    }
}
