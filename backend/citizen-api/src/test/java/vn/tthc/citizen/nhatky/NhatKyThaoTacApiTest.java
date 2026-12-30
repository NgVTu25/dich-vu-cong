/** Kiểm thử tích hợp ghi nhật ký đăng nhập trên citizen-api (F-CM-007). */
package vn.tthc.citizen.nhatky;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.assertj.core.groups.Tuple;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.ObjectMapper;
import vn.tthc.citizen.test.PostgresTestcontainer;
import vn.tthc.citizen.xacthuc.KhoaNoiBoFilter;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestcontainer.class)
@ActiveProfiles("test")
class NhatKyThaoTacApiTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;
    @Value("${tthc.security.internal-key}") String khoaNoiBo;

    @AfterEach
    void donDep() {
        jdbc.update("DELETE FROM NGUOI_DUNG WHERE TEN_DANG_NHAP LIKE '0791994%'");
    }

    ResultActions dangNhap(String ten, String matKhau) throws Exception {
        return mvc.perform(post("/api/xac-thuc/dang-nhap").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("tenDangNhap", ten, "matKhau", matKhau))));
    }

    UUID taoTaiKhoan(String soCccd, String trangThai) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO NGUOI_DUNG (ID, TEN_DANG_NHAP, MAT_KHAU_BAM, HO_TEN, VAI_TRO, SO_CCCD, EMAIL, SO_DIEN_THOAI,
                                        NGUOI_TAO, NGUOI_SUA, TRANG_THAI, GHI_CHU_DUYET)
                SELECT ?, ?, MAT_KHAU_BAM, 'Người Nhật Ký', 'CITIZEN', ?, ?, '0912345678', ?, ?, ?, 'Lý do thử'
                  FROM NGUOI_DUNG WHERE TEN_DANG_NHAP = '001090000001'""",
                id, soCccd, soCccd, soCccd + "@example.com", id, id, trangThai);
        return id;
    }

    @Test
    void UT_244_dangNhap_ghiKetQuaKhongGhiDuLieuNhap() throws Exception {
        UUID congDan = jdbc.queryForObject("SELECT ID FROM NGUOI_DUNG WHERE TEN_DANG_NHAP = '001090000001'", UUID.class);
        UUID canBo = jdbc.queryForObject("SELECT ID FROM NGUOI_DUNG WHERE TEN_DANG_NHAP = 'canbo1'", UUID.class);
        UUID choDuyet = taoTaiKhoan("079199400001", "PENDING");
        UUID biTuChoi = taoTaiKhoan("079199400002", "REJECTED");
        Timestamp batDau = Timestamp.from(Instant.now().minusMillis(1));

        dangNhap("001090000001", "Congdan@123").andExpect(status().isOk());
        dangNhap("001090000001", "matkhau-go-nham").andExpect(status().isUnauthorized());
        dangNhap("khong-ton-tai", "matkhau-go-nham").andExpect(status().isUnauthorized());
        dangNhap("canbo1", "Canbo@123").andExpect(status().isForbidden());
        dangNhap("079199400001", "Congdan@123").andExpect(status().isForbidden());
        dangNhap("079199400002", "Congdan@123").andExpect(status().isForbidden());
        dangNhap("001090000001", "").andExpect(status().isBadRequest());

        String cau = "SELECT * FROM NHAT_KY_THAO_TAC WHERE THOI_DIEM >= ? ORDER BY THOI_DIEM, ID";
        await().atMost(Duration.ofSeconds(12)).until(() -> jdbc.queryForList(cau, batDau).size() >= 6);
        List<Map<String, Object>> dong = jdbc.queryForList(cau, batDau);
        assertThat(dong).extracting(d -> d.get("thao_tac"), d -> d.get("id_nguoi_thuc_hien"),
                        d -> d.get("id_doi_tuong"), d -> d.get("chi_tiet"))
                .containsExactly(
                        Tuple.tuple("LOGIN_SUCCESS", congDan, congDan, null),
                        Tuple.tuple("LOGIN_FAILED", null, congDan, null),
                        Tuple.tuple("LOGIN_FAILED", null, null, null),
                        Tuple.tuple("LOGIN_BLOCKED", null, canBo, "WRONG_ROLE"),
                        Tuple.tuple("LOGIN_BLOCKED", null, choDuyet, "PENDING"),
                        Tuple.tuple("LOGIN_BLOCKED", null, biTuChoi, "REJECTED"));
        assertThat(dong.toString()).doesNotContain("matkhau-go-nham", "001090000001", "0791994", "khong-ton-tai");
    }

    /** IP chỉ lấy từ header khi có khóa nội bộ; request gọi thẳng bằng token thì lấy IP kết nối, không tin header. */
    @Test
    void diaChiIp_chiTinHeaderCuaMayChuWeb() throws Exception {
        String token = "Bearer " + json.readTree(dangNhap("001090000001", "Congdan@123")
                .andReturn().getResponse().getContentAsString()).get("token").asString();
        Timestamp batDau = Timestamp.from(Instant.now());
        // Gọi thẳng, có token nhưng khóa sai: header bị bỏ qua.
        mvc.perform(dangNhapVoiIp("203.0.113.1", "khoa-sai").header("Authorization", token)).andExpect(status().isOk());
        for (String ip : new String[] {"203.0.113.7", "2001:db8::1", "001090000001", "a".repeat(60), null}) {
            mvc.perform(dangNhapVoiIp(ip, khoaNoiBo)).andExpect(status().isOk());
        }
        // Không khóa, không token thì bị chặn trước khi tới API.
        mvc.perform(dangNhapVoiIp("203.0.113.9", "khoa-sai")).andExpect(status().isForbidden());

        String cau = "SELECT DIA_CHI_IP FROM NHAT_KY_THAO_TAC WHERE THOI_DIEM >= ? ORDER BY THOI_DIEM, ID";
        await().atMost(Duration.ofSeconds(12)).until(() -> jdbc.queryForList(cau, String.class, batDau).size() >= 6);
        assertThat(jdbc.queryForList(cau, String.class, batDau))
                .containsExactly("127.0.0.1", "203.0.113.7", "2001:db8::1", null, null, null);
    }

    MockHttpServletRequestBuilder dangNhapVoiIp(String ip, String khoa) throws Exception {
        var yeuCau = post("/api/xac-thuc/dang-nhap").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("tenDangNhap", "001090000001", "matKhau", "Congdan@123")))
                // Ghi đè khóa đúng mà cấu hình test có thể gắn sẵn.
                .header(KhoaNoiBoFilter.HEADER, khoa);
        return ip == null ? yeuCau : yeuCau.header(KhoaNoiBoFilter.HEADER_IP, ip);
    }
}
