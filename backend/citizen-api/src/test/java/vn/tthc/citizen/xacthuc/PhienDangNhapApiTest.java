/** Kiểm thử token làm mới và đăng xuất. */
package vn.tthc.citizen.xacthuc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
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
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import vn.tthc.citizen.test.PostgresTestcontainer;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestcontainer.class)
@ActiveProfiles("test")
class PhienDangNhapApiTest {

    static final String TEN_DANG_NHAP = "001090000001";

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired ObjectMapper json;

    @BeforeEach
    void chuanBi() {
        jdbc.update("DELETE FROM PHIEN_DANG_NHAP");
    }

    ResultActions goi(String duongDan, Map<String, String> yeuCau) throws Exception {
        return mvc.perform(post("/api/xac-thuc/" + duongDan).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(yeuCau)));
    }

    ResultActions lamMoi(String token) throws Exception { return goi("lam-moi", Map.of("tokenLamMoi", token)); }

    JsonNode docJson(ResultActions ketQua) throws Exception {
        return json.readTree(ketQua.andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
    }

    JsonNode dangNhap() throws Exception {
        return docJson(goi("dang-nhap", Map.of("tenDangNhap", TEN_DANG_NHAP, "matKhau", "Congdan@123")));
    }

    int demPhien() { return jdbc.queryForObject("SELECT count(*) FROM PHIEN_DANG_NHAP", Integer.class); }

    @Test
    void UT_293_canBoBiKhoa_dangNhapCongNguoiDan_403() throws Exception {
        jdbc.update("UPDATE NGUOI_DUNG SET TRANG_THAI = 'LOCKED' WHERE TEN_DANG_NHAP = 'canbo1'");
        try {
            goi("dang-nhap", Map.of("tenDangNhap", "canbo1", "matKhau", "Canbo@123")).andExpect(status().isForbidden());
        } finally {
            jdbc.update("UPDATE NGUOI_DUNG SET TRANG_THAI = 'ACTIVE' WHERE TEN_DANG_NHAP = 'canbo1'");
        }
    }

    @Test
    void login_returnsRefreshToken_andStoresOnlyItsHash() throws Exception {
        JsonNode phien = dangNhap();
        assertThat(Duration.between(Instant.now(), Instant.parse(phien.get("tokenLamMoiHetHanLuc").asString())))
                .isBetween(Duration.ofMinutes(10080 - 1), Duration.ofMinutes(10080));
        assertThat(jdbc.queryForObject("SELECT MA_BAM FROM PHIEN_DANG_NHAP", String.class))
                .hasSize(64).isNotEqualTo(phien.get("tokenLamMoi").asString());
    }

    @Test
    void refresh_rotatesToken_keepsSessionExpiry_andNewAccessTokenWorks() throws Exception {
        JsonNode phien = dangNhap();
        JsonNode phienMoi = docJson(lamMoi(phien.get("tokenLamMoi").asString()));
        assertThat(phienMoi.get("tokenLamMoi")).isNotEqualTo(phien.get("tokenLamMoi"));
        assertThat(Duration.between(Instant.parse(phienMoi.get("tokenLamMoiHetHanLuc").asString()),
                Instant.parse(phien.get("tokenLamMoiHetHanLuc").asString())).abs()).isLessThan(Duration.ofMillis(1));
        mvc.perform(get("/api/xac-thuc/toi").header("Authorization", "Bearer " + phienMoi.get("token").asString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.tenDangNhap").value(TEN_DANG_NHAP));
        lamMoi(phienMoi.get("tokenLamMoi").asString()).andExpect(status().isOk());
        assertThat(demPhien()).isEqualTo(1);
    }

    @Test
    void refresh_concurrentRequests_onlyOneRotates_allStaySignedIn() throws Exception {
        String token = dangNhap().get("tokenLamMoi").asString();
        Callable<JsonNode> lanGoi = () -> docJson(lamMoi(token));
        try (var luong = Executors.newFixedThreadPool(5)) {
            int soTokenMoi = 0;
            for (var ketQua : luong.invokeAll(List.of(lanGoi, lanGoi, lanGoi, lanGoi, lanGoi))) {
                assertThat(ketQua.get().get("token").asString()).isNotBlank();
                if (!ketQua.get().get("tokenLamMoi").isNull()) soTokenMoi++;
            }
            assertThat(soTokenMoi).isEqualTo(1);
        }
    }

    @Test
    void refresh_oldTokenReusedLater_revokesWholeSession() throws Exception {
        String tokenCu = dangNhap().get("tokenLamMoi").asString();
        String tokenMoi = docJson(lamMoi(tokenCu)).get("tokenLamMoi").asString();
        lamMoi(tokenCu).andExpect(status().isOk()).andExpect(jsonPath("$.tokenLamMoi", nullValue()));
        jdbc.update("UPDATE PHIEN_DANG_NHAP SET NGAY_SUA = now() - INTERVAL '31 seconds'");
        lamMoi(tokenCu).andExpect(status().isUnauthorized());
        assertThat(demPhien()).isZero();
        lamMoi(tokenMoi).andExpect(status().isUnauthorized());
    }

    @Test
    void refresh_unknownMissingOrExpiredToken_returns401() throws Exception {
        lamMoi("khong-ton-tai").andExpect(status().isUnauthorized());
        goi("lam-moi", Map.of()).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Phiên đăng nhập đã hết hạn."));
        String token = dangNhap().get("tokenLamMoi").asString();
        jdbc.update("UPDATE PHIEN_DANG_NHAP SET HET_HAN_LUC = now()");
        lamMoi(token).andExpect(status().isUnauthorized());
        dangNhap();
        assertThat(demPhien()).isEqualTo(1);
    }

    @Test
    void refresh_accountNoLongerActiveOrOtherPortal_returns401() throws Exception {
        for (String[] doi : new String[][] {{"TRANG_THAI", "PENDING"}, {"VAI_TRO", "OFFICER"}}) {
            String token = dangNhap().get("tokenLamMoi").asString();
            String giaTriCu = jdbc.queryForObject("SELECT " + doi[0] + " FROM NGUOI_DUNG WHERE TEN_DANG_NHAP = ?",
                    String.class, TEN_DANG_NHAP);
            String sql = "UPDATE NGUOI_DUNG SET " + doi[0] + " = ? WHERE TEN_DANG_NHAP = ?";
            jdbc.update(sql, doi[1], TEN_DANG_NHAP);
            try {
                lamMoi(token).andExpect(status().isUnauthorized());
            } finally {
                jdbc.update(sql, giaTriCu, TEN_DANG_NHAP);
            }
        }
    }

    @Test
    void logout_revokesOnlyThisSession_andIsRepeatable() throws Exception {
        String tokenMayKhac = dangNhap().get("tokenLamMoi").asString();
        String token = dangNhap().get("tokenLamMoi").asString();
        goi("dang-xuat", Map.of("tokenLamMoi", token)).andExpect(status().isNoContent());
        goi("dang-xuat", Map.of("tokenLamMoi", token)).andExpect(status().isNoContent());
        lamMoi(token).andExpect(status().isUnauthorized());
        lamMoi(tokenMayKhac).andExpect(status().isOk());
    }

    @Test
    void login_accessTokenLives15Minutes() throws Exception {
        Instant hetHanLuc = Instant.parse(dangNhap().get("hetHanLuc").asString());
        assertThat(Duration.between(Instant.now(), hetHanLuc)).isBetween(Duration.ofMinutes(14), Duration.ofMinutes(15));
    }
}
