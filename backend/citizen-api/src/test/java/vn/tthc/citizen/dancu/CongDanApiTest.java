/* API điền sẵn và khóa trường tờ khai trên PostgreSQL thật (UT-060, UT-061, UT-063, UT-065, UT-066, UT-067). */
package vn.tthc.citizen.dancu;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
import vn.tthc.citizen.taikhoan.NguoiDungRepository;
import vn.tthc.citizen.xacthuc.JwtService;
import vn.tthc.citizen.test.PostgresTestcontainer;
import vn.tthc.citizen.test.ToKhaiMau;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestcontainer.class)
@ActiveProfiles("test")
class CongDanApiTest {

    @Autowired MockMvc mvc;
    @Autowired JwtService jwtService;
    @Autowired NguoiDungRepository users;
    @Autowired JdbcTemplate jdbc;

    /** Mỗi thủ tục chỉ được một nháp, nên test sau không dùng lại nháp của test trước. */
    @BeforeEach
    void xoaNhap() {
        jdbc.update("DELETE FROM HO_SO WHERE TRANG_THAI = 'DRAFT'");
    }

    String bearer(String soCccd) {
        return "Bearer " + jwtService.phatHanh(users.findByTenDangNhap(soCccd).orElseThrow()).value();
    }

    ResultActions layDienSan(String soCccd, String maThuTuc) throws Exception {
        return mvc.perform(get("/api/du-lieu-dan-cu/toi/dien-san").param("maThuTuc", maThuTuc)
                .header("Authorization", bearer(soCccd)));
    }

    ResultActions taoHoSo(String maThuTuc, String duLieuToKhai) throws Exception {
        return mvc.perform(post("/api/ho-so").header("Authorization", bearer("001090000001"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"maThuTuc\":\"" + maThuTuc + "\",\"duLieuToKhai\":" + duLieuToKhai + "}"));
    }

    @Test
    void UT_060_tamTru_returnsOwnData_withLockFlagsAndCondition() throws Exception {
        layDienSan("001090000001", "TAM_TRU").andExpect(status().isOk())
                .andExpect(jsonPath("$.coDuLieu").value(true))
                .andExpect(jsonPath("$.truong[?(@.khoa == 'hoTen')].giaTri").value("Nguyễn Văn An"))
                .andExpect(jsonPath("$.truong[?(@.khoa == 'ngaySinh')].giaTri").value("1990-05-20T00:00:00+07:00"))
                .andExpect(jsonPath("$.truong[?(@.khoa == 'hoTen')].khoaSua").value(true))
                .andExpect(jsonPath("$.truong[?(@.khoa == 'sdtLienHe')].khoaSua").value(false))
                .andExpect(jsonPath("$.truong[0].dienKhi.khoa").value("doiTuongKhai"));
    }

    @Test
    void thuongTru_returnsOwnData_withLockFlagsAndCondition() throws Exception {
        layDienSan("001090000001", "THUONG_TRU").andExpect(status().isOk())
                .andExpect(jsonPath("$.coDuLieu").value(true))
                .andExpect(jsonPath("$.truong[?(@.khoa == 'hoTen')].giaTri").value("Nguyễn Văn An"))
                .andExpect(jsonPath("$.truong[?(@.khoa == 'ngaySinh')].giaTri").value("1990-05-20T00:00:00+07:00"))
                .andExpect(jsonPath("$.truong[?(@.khoa == 'hoTen')].khoaSua").value(true))
                .andExpect(jsonPath("$.truong[?(@.khoa == 'sdtLienHe')].khoaSua").value(false))
                .andExpect(jsonPath("$.truong[0].dienKhi.khoa").value("doiTuongKhai"));
    }

    @Test
    void UT_061_tamVang_addressFollowsHouseholdType() throws Exception {
        layDienSan("001090000002", "TAM_VANG").andExpect(status().isOk())
                .andExpect(jsonPath("$.truong[?(@.khoa == 'xaCuTru' && @.dieuKien.bang == 'THUONG_TRU')].giaTri").value(4))
                .andExpect(jsonPath("$.truong[?(@.khoa == 'xaCuTru' && @.dieuKien.bang == 'TAM_TRU')].giaTri").value(8));
    }

    @Test
    void UT_063_badRequests_andAnonymousRejected() throws Exception {
        layDienSan("001090000001", " ").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.maThuTuc").exists());
        layDienSan("001090000001", "XYZ").andExpect(status().isNotFound());
        mvc.perform(get("/api/du-lieu-dan-cu/toi/dien-san").param("maThuTuc", "GPLX"))
                .andExpect(status().is4xxClientError());
    }

    @Test
    void UT_065_create_overwritesLockedFields_keepsEditableOnes() throws Exception {
        taoHoSo("GPLX", "{\"hoTen\":\"Người Khác\",\"soDienThoaiLienHe\":\"0988888888\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.duLieuToKhai.hoTen").value("Nguyễn Văn An"))
                .andExpect(jsonPath("$.duLieuToKhai.soCccd").value("001090000001"))
                .andExpect(jsonPath("$.duLieuToKhai.soDienThoaiLienHe").value("0988888888"));
    }

    @Test
    void UT_065_save_keepsClearedContactField_andStillLocksIdentity() throws Exception {
        String body = taoHoSo("GPLX", "{}").andReturn().getResponse().getContentAsString();
        String id = com.jayway.jsonpath.JsonPath.read(body, "$.id");
        mvc.perform(put("/api/ho-so/{id}", id).header("Authorization", bearer("001090000001"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"duLieuToKhai\":{\"hoTen\":\"Người Khác\",\"thuDienTu\":\"\"}}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.duLieuToKhai.hoTen").value("Nguyễn Văn An"))
                .andExpect(jsonPath("$.duLieuToKhai.thuDienTu").value(""));
    }

    @Test
    void UT_067_submitAndResubmit_overwriteLockedFieldsChangedInDatabase() throws Exception {
        String body = taoHoSo("TAM_VANG", ToKhaiMau.cua("TAM_VANG")).andReturn().getResponse().getContentAsString();
        String id = com.jayway.jsonpath.JsonPath.read(body, "$.id");

        suaHoTenTrongCsdl(id);
        mvc.perform(post("/api/ho-so/{id}/nop", id).header("Authorization", bearer("001090000001")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.duLieuToKhai.hoTen").value("Nguyễn Văn An"));

        suaHoTenTrongCsdl(id);
        jdbc.update("UPDATE HO_SO SET TRANG_THAI = 'NEED_SUPPLEMENT' WHERE ID = ?::uuid", id);
        mvc.perform(post("/api/ho-so/{id}/nop-bo-sung", id).header("Authorization", bearer("001090000001")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.duLieuToKhai.hoTen").value("Nguyễn Văn An"));
    }

    private void suaHoTenTrongCsdl(String id) {
        jdbc.update("UPDATE HO_SO SET DU_LIEU_TO_KHAI = jsonb_set(DU_LIEU_TO_KHAI, '{hoTen}', '\"Sai Tên\"') WHERE ID = ?::uuid", id);
    }

    @Test
    void UT_066_filingForSomeoneElse_isNotLocked() throws Exception {
        taoHoSo("TAM_TRU", "{\"doiTuongKhai\":\"KHAI_HO\",\"hoTen\":\"Lê Văn Khai\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.duLieuToKhai.hoTen").value("Lê Văn Khai"));
    }
}
