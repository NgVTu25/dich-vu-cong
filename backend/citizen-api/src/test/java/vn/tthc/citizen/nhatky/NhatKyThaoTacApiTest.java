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
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.ObjectMapper;
import vn.tthc.citizen.test.PostgresTestcontainer;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestcontainer.class)
@ActiveProfiles("test")
class NhatKyThaoTacApiTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;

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
}
