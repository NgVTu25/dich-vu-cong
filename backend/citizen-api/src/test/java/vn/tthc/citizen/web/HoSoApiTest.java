/* API hồ sơ của người dân trên PostgreSQL thật (UT-025..UT-032, UT-058). */
package vn.tthc.citizen.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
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
import vn.tthc.citizen.repo.NguoiDungRepository;
import vn.tthc.citizen.security.JwtService;
import vn.tthc.citizen.test.PostgresTestcontainer;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestcontainer.class)
@ActiveProfiles("test")
class HoSoApiTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;
    @Autowired JwtService jwtService;
    @Autowired NguoiDungRepository users;

    String congDan1;
    String congDan2;

    @BeforeEach
    void layToken() {
        congDan1 = bearer("001090000001");
        congDan2 = bearer("001090000002");
    }

    String bearer(String soCccd) {
        return "Bearer " + jwtService.phatHanh(users.findByTenDangNhap(soCccd).orElseThrow()).value();
    }

    JsonNode docJson(ResultActions ketQua) throws Exception {
        return json.readTree(ketQua.andReturn().getResponse().getContentAsString());
    }

    ResultActions tao(String token, String body) throws Exception {
        return mvc.perform(post("/api/ho-so").header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    String taoNhap(String token, String maThuTuc) throws Exception {
        return docJson(tao(token, "{\"maThuTuc\":\"" + maThuTuc + "\",\"duLieuToKhai\":{\"hoTen\":\"A\"}}")
                .andExpect(status().isCreated())).get("id").asString();
    }

    ResultActions luu(String token, String id, String body) throws Exception {
        return mvc.perform(put("/api/ho-so/{id}", id).header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    ResultActions xem(String token, String id) throws Exception {
        return mvc.perform(get("/api/ho-so/{id}", id).header("Authorization", token));
    }

    @Test
    void UT_025_create_returnsDraftWithCreateEvent() throws Exception {
        int phienBan = jdbc.queryForObject("SELECT PHIEN_BAN FROM THU_TUC WHERE MA_THU_TUC = 'TAM_TRU'", Integer.class);
        String id = docJson(tao(congDan1, "{\"maThuTuc\":\"TAM_TRU\",\"duLieuToKhai\":{\"hoTen\":\"A\"}}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.trangThai").value("DRAFT"))
                .andExpect(jsonPath("$.maHoSo", nullValue()))
                .andExpect(jsonPath("$.phienBanBieuMau").value(phienBan))
                .andExpect(jsonPath("$.duLieuToKhai.hoTen").value("A"))
                .andExpect(jsonPath("$.bieuMau.components").isArray())
                .andExpect(jsonPath("$.lichSu[0].thaoTac").value("CREATE"))
                .andExpect(jsonPath("$.lichSu[0].trangThaiSau").value("DRAFT"))
                .andExpect(jsonPath("$.lichSu[0].tenNguoiThucHien").value("Nguyễn Văn An"))).get("id").asString();
        xem(congDan1, id).andExpect(status().isOk()).andExpect(jsonPath("$.duLieuToKhai.hoTen").value("A"));
    }

    @Test
    void UT_026_create_invalidInput_returnsFieldErrors() throws Exception {
        tao(congDan1, "{\"duLieuToKhai\":[1]}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MSG-E006"))
                .andExpect(jsonPath("$.fields.maThuTuc").value("Vui lòng chọn thủ tục."))
                .andExpect(jsonPath("$.fields.duLieuToKhai").value("Dữ liệu tờ khai không đúng định dạng."));
    }

    @ParameterizedTest
    @ValueSource(strings = {"KHONG_CO", "THUONG_TRU"})
    void UT_027_create_unknownOrInactiveProcedure_returns404(String maThuTuc) throws Exception {
        tao(congDan1, "{\"maThuTuc\":\"" + maThuTuc + "\"}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("MSG-E010"))
                .andExpect(jsonPath("$.message").value("Không tìm thấy thủ tục."));
    }

    @Test
    void UT_028_create_withoutToken_returns401() throws Exception {
        mvc.perform(post("/api/ho-so").contentType(MediaType.APPLICATION_JSON).content("{\"maThuTuc\":\"TAM_TRU\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void UT_029_update_savesFormData() throws Exception {
        String id = taoNhap(congDan1, "TAM_TRU");
        luu(congDan1, id, "{\"duLieuToKhai\":{\"hoTen\":\"B\"}}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.duLieuToKhai.hoTen").value("B"));
        assertThat(jdbc.queryForObject("""
                SELECT DU_LIEU_TO_KHAI ->> 'hoTen' = 'B' AND NGAY_SUA >= NGAY_TAO FROM HO_SO WHERE ID = ?::uuid
                """, Boolean.class, id)).isTrue();
    }

    @Test
    void UT_030_update_otherOwnerOrInvalidId_returns404() throws Exception {
        for (String id : new String[] {taoNhap(congDan1, "TAM_TRU"), "abc"}) {
            luu(congDan2, id, "{\"duLieuToKhai\":{}}")
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.message").value("Không tìm thấy hồ sơ."));
        }
    }

    @Test
    void UT_031_update_submitted_returns409() throws Exception {
        String id = taoNhap(congDan1, "TAM_TRU");
        jdbc.update("UPDATE HO_SO SET TRANG_THAI = 'SUBMITTED' WHERE ID = ?::uuid", id);
        luu(congDan1, id, "{\"duLieuToKhai\":{}}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MSG-E011"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"duLieuToKhai\":null}", "{\"duLieuToKhai\":\"x\"}"})
    void UT_032_update_invalidFormData_returns400(String body) throws Exception {
        luu(congDan1, taoNhap(congDan1, "TAM_TRU"), body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MSG-E006"))
                .andExpect(jsonPath("$.fields.duLieuToKhai").exists());
    }

    @Test
    void UT_058_detail_otherOwnerOrUnknown_returns404() throws Exception {
        for (String id : new String[] {taoNhap(congDan1, "TAM_TRU"), UUID.randomUUID().toString()}) {
            xem(congDan2, id).andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("MSG-E010"));
        }
    }
}
