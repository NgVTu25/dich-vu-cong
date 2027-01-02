/** Mọi request phải có khóa nội bộ của máy chủ web, kể cả khi đã đăng nhập, trừ kiểm tra sức khỏe. */
package vn.tthc.citizen.xacthuc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import vn.tthc.citizen.taikhoan.NguoiDungRepository;
import vn.tthc.citizen.test.PostgresTestcontainer;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestcontainer.class)
@ActiveProfiles("test")
class KhoaNoiBoApiTest {

    @Autowired MockMvc mvc;
    @Autowired JwtService jwtService;
    @Autowired NguoiDungRepository users;

    @Test
    void withoutAccessToken_internalKeyIsRequired_exceptForHealth() throws Exception {
        for (String khoa : new String[] {"", "sai-khoa"}) {
            mvc.perform(post("/api/xac-thuc/dang-nhap").header(KhoaNoiBoFilter.HEADER, khoa)
                            .contentType(MediaType.APPLICATION_JSON).content("{}"))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.message").value("Cần gọi qua máy chủ web."));
        }
        mvc.perform(get("/actuator/health").header(KhoaNoiBoFilter.HEADER, "")).andExpect(status().isOk());
    }

    @Test
    void withAccessToken_internalKeyIsStillRequired() throws Exception {
        String token = jwtService.phatHanh(users.findByTenDangNhap("001090000001").orElseThrow()).value();
        for (String khoa : new String[] {"", "sai-khoa"}) {
            mvc.perform(get("/api/xac-thuc/toi").header(KhoaNoiBoFilter.HEADER, khoa).header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.message").value("Cần gọi qua máy chủ web."));
        }
        mvc.perform(get("/api/xac-thuc/toi").header("Authorization", "Bearer " + token)).andExpect(status().isOk());
        // Có khóa mà token hỏng thì vẫn 401, để máy chủ web làm mới phiên hoặc đăng xuất.
        mvc.perform(get("/api/xac-thuc/toi").header("Authorization", "Bearer sai")).andExpect(status().isUnauthorized());
    }

    @Test
    void internalKeyAlone_doesNotOpenApisThatNeedLogin() throws Exception {
        mvc.perform(get("/api/xac-thuc/toi")).andExpect(status().isUnauthorized());
    }
}
