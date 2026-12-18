/* API danh mục và chi tiết thủ tục: công khai, chạy trên PostgreSQL thật (Testcontainers). */
package vn.tthc.citizen.web;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import vn.tthc.citizen.test.PostgresTestcontainer;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestcontainer.class)
@ActiveProfiles("test")
class ThuTucControllerTest {

    @Autowired
    MockMvc mvc;

    @Test
    @DisplayName("Danh mục công khai có đủ 3 thủ tục mẫu, không kèm form schema")
    void listProcedures() throws Exception {
        mvc.perform(get("/api/procedures"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[*].code", hasItems("TAM_TRU", "TAM_VANG", "GPLX")))
                .andExpect(jsonPath("$[*].code", not(hasItem("THUONG_TRU"))))
                .andExpect(jsonPath("$[0].formSchema").doesNotExist());
    }

    @Test
    @DisplayName("Chi tiết thủ tục tạm trú trả về form.io schema và danh sách giấy tờ")
    void getProcedureWithSchema() throws Exception {
        mvc.perform(get("/api/procedures/TAM_TRU"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.processingDays").value(3))
                .andExpect(jsonPath("$.formSchema.display").value("form"))
                .andExpect(jsonPath("$.formSchema.components[0].key").value("panelCoQuanThucHien"))
                .andExpect(jsonPath("$.requiredDocuments[0].code").value("CT01"));
    }

    @Test
    @DisplayName("Khai báo tạm vắng: 01 ngày làm việc, miễn phí, không có giấy tờ đính kèm (QA-18)")
    void getTamVang() throws Exception {
        mvc.perform(get("/api/procedures/TAM_VANG"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.processingDays").value(1))
                .andExpect(jsonPath("$.fee").value("Miễn lệ phí"))
                .andExpect(jsonPath("$.requiredDocuments", hasSize(0)))
                .andExpect(jsonPath("$.formSchema.components[0].key").value("panelCoQuanThucHien"));
    }

    @Test
    @DisplayName("GPLX gồm cấp đổi và cấp lại: 05 ngày làm việc (QA-18)")
    void getGplx() throws Exception {
        mvc.perform(get("/api/procedures/GPLX"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Cấp đổi, cấp lại giấy phép lái xe"))
                .andExpect(jsonPath("$.processingDays").value(5))
                .andExpect(jsonPath("$.formSchema.components[0].key").value("panelThongTinChung"))
                .andExpect(jsonPath("$.requiredDocuments[0].code").value("ANH_CHAN_DUNG_3X4"));
    }

    @Test
    @DisplayName("Đăng ký thường trú đã bỏ khỏi phạm vi (DANG_AP_DUNG = false) trả về 404 (QA-17)")
    void thuongTruInactive() throws Exception {
        mvc.perform(get("/api/procedures/THUONG_TRU")).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Mã thủ tục không tồn tại trả về 404")
    void unknownProcedure() throws Exception {
        mvc.perform(get("/api/procedures/KHONG_CO")).andExpect(status().isNotFound());
    }
}
