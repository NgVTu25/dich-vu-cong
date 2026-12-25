/** Kiểm thử request không có access token phải có khóa nội bộ; request đã đăng nhập thì không cần. */
package vn.tthc.citizen.web;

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
import vn.tthc.citizen.repo.NguoiDungRepository;
import vn.tthc.citizen.security.JwtService;
import vn.tthc.citizen.security.KhoaNoiBoFilter;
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
                    .andExpect(jsonPath("$.message").value("Cần đăng nhập hoặc gọi qua máy chủ web."));
        }
        mvc.perform(get("/actuator/health").header(KhoaNoiBoFilter.HEADER, "")).andExpect(status().isOk());
    }

    @Test
    void withAccessToken_internalKeyIsNotNeeded() throws Exception {
        String token = jwtService.phatHanh(users.findByTenDangNhap("001090000001").orElseThrow()).value();
        mvc.perform(get("/api/xac-thuc/toi").header(KhoaNoiBoFilter.HEADER, "").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        mvc.perform(get("/api/xac-thuc/toi").header(KhoaNoiBoFilter.HEADER, "").header("Authorization", "Bearer sai"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void internalKeyAlone_doesNotOpenApisThatNeedLogin() throws Exception {
        mvc.perform(get("/api/xac-thuc/toi")).andExpect(status().isUnauthorized());
    }
}
