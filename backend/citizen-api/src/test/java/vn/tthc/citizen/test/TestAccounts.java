/* Tiện ích test: đăng nhập tài khoản mẫu, tạo tài khoản người dân mới đã được duyệt (F-OFF-014). */
package vn.tthc.citizen.test;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

public final class TestAccounts {

    public static final String PASSWORD = "Congdan@123";

    private TestAccounts() {
    }

    public static String token(MockMvc mvc, ObjectMapper json, String username) throws Exception {
        return token(mvc, json, username, PASSWORD);
    }

    public static String token(MockMvc mvc, ObjectMapper json, String username, String password) throws Exception {
        String body = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return "Bearer " + json.readTree(body).get("accessToken").asString();
    }

    public static void register(MockMvc mvc, String citizenId) throws Exception {
        String body = """
                {"fullName":"Người Dân Mới","citizenId":"%s","phone":"0912345678","email":"%s@example.com",
                 "password":"%s","provinceCode":1,"provinceName":"Thành phố Hà Nội","wardCode":4,
                 "wardName":"Phường Ba Đình","addressDetail":"Số 1 phố Mới"}""".formatted(citizenId, citizenId, PASSWORD);
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated());
    }

    public static String registerActive(MockMvc mvc, ObjectMapper json, JdbcTemplate jdbc, String citizenId)
            throws Exception {
        register(mvc, citizenId);
        jdbc.update("UPDATE NGUOI_DUNG SET TRANG_THAI = 'ACTIVE' WHERE SO_CCCD = ?", citizenId);
        return token(mvc, json, citizenId);
    }
}
