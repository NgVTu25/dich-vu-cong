/** ADMIN quản trị thủ tục, không mở hay xử lý hồ sơ và tài khoản của người dân (ACT-03). */
package vn.tthc.officer.xacthuc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import vn.tthc.officer.taikhoan.NguoiDungRepository;
import vn.tthc.officer.test.PostgresTestcontainer;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestcontainer.class)
@ActiveProfiles("test")
class PhanQuyenApiTest {

    @Autowired MockMvc mvc;
    @Autowired JwtService jwtService;
    @Autowired NguoiDungRepository nguoiDungRepository;

    String bearer(String tenDangNhap) {
        return "Bearer " + jwtService.phatHanh(nguoiDungRepository.findByTenDangNhap(tenDangNhap).orElseThrow()).value();
    }

    @ParameterizedTest
    @CsvSource({
        "GET,  /api/ho-so",
        "GET,  /api/ho-so/{id}",
        "GET,  /api/ho-so/{id}/doi-chieu",
        "GET,  /api/ho-so/{id}/tep/{id}",
        "POST, /api/ho-so/{id}/tiep-nhan",
        "POST, /api/ho-so/{id}/quyet-dinh",
        "GET,  /api/tai-khoan-cong-dan",
        "GET,  /api/tai-khoan-cong-dan/{id}",
        "POST, /api/tai-khoan-cong-dan/{id}/xet-duyet",
        "POST, /api/tai-khoan-cong-dan/tu-dong-tu-choi"
    })
    void quanTri_khongVaoDuocDuLieuNguoiDan(String phuongThuc, String duongDan) throws Exception {
        String diaChi = duongDan.replace("{id}", UUID.randomUUID().toString());
        mvc.perform(request(HttpMethod.valueOf(phuongThuc), diaChi).header("Authorization", bearer("admin"))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void quanTri_vanDungChucNangQuanTri_canBoThiKhong() throws Exception {
        for (String duongDan : new String[] {"/api/thong-ke/ho-so", "/api/nhat-ky", "/api/thu-tuc"}) {
            mvc.perform(get(duongDan).header("Authorization", bearer("admin"))).andExpect(status().isOk());
            mvc.perform(get(duongDan).header("Authorization", bearer("canbo1"))).andExpect(status().isForbidden());
        }
        mvc.perform(get("/api/xac-thuc/toi").header("Authorization", bearer("admin"))).andExpect(status().isOk());
    }
}
