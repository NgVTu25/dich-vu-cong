/* DD-API-CIT-014, DD-API-CIT-015 – danh mục và chi tiết thủ tục trên PostgreSQL thật (UT-155..UT-161). */
package vn.tthc.citizen.web;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;
import vn.tthc.citizen.config.TthcProperties;
import vn.tthc.citizen.repo.NguoiDungRepository;
import vn.tthc.citizen.security.JwtService;
import vn.tthc.citizen.test.PostgresTestcontainer;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestcontainer.class)
@ActiveProfiles("test")
class ThuTucApiTest {

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired TthcProperties props;
    @Autowired NguoiDungRepository users;

    ResultActions danhSach() throws Exception { return mvc.perform(get("/api/procedures")); }

    ResultActions chiTiet(String maThuTuc) throws Exception { return mvc.perform(get("/api/procedures/{code}", maThuTuc)); }

    @Test
    void UT_155_list_withoutToken_returnsActiveProceduresOnly_withoutForm() throws Exception {
        danhSach()
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].code", contains("GPLX", "TAM_TRU", "TAM_VANG")))
                .andExpect(jsonPath("$[*].formSchema").doesNotExist())
                .andExpect(jsonPath("$[*].legalBasis").doesNotExist())
                .andExpect(jsonPath("$[*].description").doesNotExist());
    }

    @Test
    void UT_156_list_returnsGuidanceOfEachProcedure() throws Exception {
        danhSach()
                .andExpect(jsonPath("$[0].name").value("Cấp đổi, cấp lại giấy phép lái xe"))
                .andExpect(jsonPath("$[0].nationalCode").value("1.002809"))
                .andExpect(jsonPath("$[0].processingDays").value(5))
                .andExpect(jsonPath("$[0].requiredDocuments", hasSize(4)))
                .andExpect(jsonPath("$[1].name").value("Đăng ký tạm trú"))
                .andExpect(jsonPath("$[1].nationalCode").value("1.004194"))
                .andExpect(jsonPath("$[1].field").value("Đăng ký, quản lý cư trú"))
                .andExpect(jsonPath("$[1].agency").value("Công an cấp xã nơi đăng ký tạm trú"))
                .andExpect(jsonPath("$[1].processingDays").value(3))
                .andExpect(jsonPath("$[1].requiredDocuments", hasSize(3)))
                .andExpect(jsonPath("$[2].nationalCode", nullValue()))
                .andExpect(jsonPath("$[2].processingDays").value(1))
                .andExpect(jsonPath("$[2].fee").value("Miễn lệ phí"))
                .andExpect(jsonPath("$[2].requiredDocuments", hasSize(0)));
    }

    @Test
    @Transactional
    void UT_157_list_noActiveProcedure_returnsEmptyArray() throws Exception {
        jdbc.update("UPDATE THU_TUC SET DANG_AP_DUNG = FALSE");
        danhSach().andExpect(status().isOk()).andExpect(content().json("[]"));
    }

    @Test
    void UT_158_detail_withoutToken_returnsGuidanceAndForm() throws Exception {
        chiTiet("TAM_TRU")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("TAM_TRU"))
                .andExpect(jsonPath("$.nationalCode").value("1.004194"))
                .andExpect(jsonPath("$.requiredDocuments[0].code").value("CT01"))
                .andExpect(jsonPath("$.formSchema.components[0].key").value("panelCoQuanThucHien"))
                .andExpect(jsonPath("$.legalBasis", notNullValue()))
                .andExpect(jsonPath("$.description", notNullValue()))
                .andExpect(jsonPath("$.id").doesNotExist())
                .andExpect(jsonPath("$.version").doesNotExist())
                .andExpect(jsonPath("$.prefillMapping").doesNotExist());
    }

    @Test
    void UT_159_detail_returnsDocumentRulesAsStored() throws Exception {
        chiTiet("GPLX")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.requiredDocuments[0].code").value("ANH_CHAN_DUNG_3X4"))
                .andExpect(jsonPath("$.requiredDocuments[0].fileTypes", contains("jpg", "jpeg", "png")))
                .andExpect(jsonPath("$.requiredDocuments[0].maxSizeKb").value(700))
                .andExpect(jsonPath("$.requiredDocuments[1].code").value("GIAY_PHEP_LAI_XE"))
                .andExpect(jsonPath("$.requiredDocuments[1].note").value("Bắt buộc khi chọn Cấp đổi GPLX"));
        chiTiet("TAM_VANG")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nationalCode", nullValue()))
                .andExpect(jsonPath("$.requiredDocuments", hasSize(0)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"KHONG_CO", "THUONG_TRU", "tam_tru"})
    void UT_160_detail_unknownOrInactive_returns404(String maThuTuc) throws Exception {
        chiTiet(maThuTuc)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("MSG-E010"))
                .andExpect(jsonPath("$.message").value("Không tìm thấy thủ tục."));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/procedures", "/api/procedures/TAM_TRU"})
    void UT_161_tokenIsStillCheckedWhenSent(String duongDan) throws Exception {
        var khoaKhac = new TthcProperties.Jwt("another-secret-0123456789-abcdefghij", props.jwt().issuer(), 60);
        mvc.perform(get(duongDan).header("Authorization", bearer(props.jwt()))).andExpect(status().isOk());
        mvc.perform(get(duongDan).header("Authorization", bearer(khoaKhac))).andExpect(status().isUnauthorized());
    }

    private String bearer(TthcProperties.Jwt cauHinh) {
        return "Bearer " + new JwtService(new TthcProperties(cauHinh, null, null, null))
                .phatHanh(users.findByTenDangNhap("001090000001").orElseThrow()).value();
    }
}
