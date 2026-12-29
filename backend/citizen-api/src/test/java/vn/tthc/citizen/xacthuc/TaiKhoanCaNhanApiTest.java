/** Kiểm thử sửa thông tin liên hệ và đổi mật khẩu (UT-144..UT-146). */
package vn.tthc.citizen.xacthuc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.AfterEach;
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
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.ObjectMapper;
import vn.tthc.citizen.test.PostgresTestcontainer;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestcontainer.class)
@ActiveProfiles("test")
class TaiKhoanCaNhanApiTest {

    static final String TEN = "001090000001";
    static final String MAT_KHAU = "Congdan@123";
    static final String MOI = "MatKhauMoi@9";

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired ObjectMapper json;
    @Autowired TransactionTemplate giaoDich;

    Map<String, Object> banDau;
    String token;

    // Test sửa tài khoản mẫu dùng chung với test khác nên phải trả lại như cũ.
    @BeforeEach
    void chuanBi() throws Exception {
        banDau = jdbc.queryForMap("SELECT MAT_KHAU_BAM, EMAIL, SO_DIEN_THOAI FROM NGUOI_DUNG WHERE TEN_DANG_NHAP = ?", TEN);
        token = json.readTree(dangNhap(MAT_KHAU).andExpect(status().isOk()).andReturn().getResponse().getContentAsString())
                .get("token").asString();
        jdbc.update("DELETE FROM NHAT_KY_THAO_TAC");
    }

    @AfterEach
    void traLai() {
        jdbc.update("""
                UPDATE NGUOI_DUNG SET MAT_KHAU_BAM = ?, EMAIL = ?, SO_DIEN_THOAI = ?,
                       SO_LAN_DANG_NHAP_SAI = 0, KHOA_DANG_NHAP_DEN = NULL WHERE TEN_DANG_NHAP = ?""",
                banDau.get("mat_khau_bam"), banDau.get("email"), banDau.get("so_dien_thoai"), TEN);
        jdbc.update("DELETE FROM PHIEN_DANG_NHAP");
    }

    ResultActions dangNhap(String matKhau) throws Exception {
        return mvc.perform(post("/api/xac-thuc/dang-nhap").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("tenDangNhap", TEN, "matKhau", matKhau))));
    }

    ResultActions sua(String duongDan, Map<String, String> yeuCau) throws Exception {
        return mvc.perform(put("/api/xac-thuc/" + duongDan).header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(yeuCau)));
    }

    ResultActions doiMatKhau(String hienTai, String moi) throws Exception {
        return sua("toi/mat-khau", Map.of("matKhauHienTai", hienTai, "matKhauMoi", moi));
    }

    int dem(String sql) { return jdbc.queryForObject(sql, Integer.class); }

    @Test
    void updateContact_normalizesAndAuditsOnlyRealChanges() throws Exception {
        var yeuCau = Map.of("email", "  Moi@Example.VN ", "soDienThoai", "0987654321");
        sua("toi", yeuCau).andExpect(status().isOk()).andExpect(jsonPath("$.email").value("moi@example.vn"))
                .andExpect(jsonPath("$.soDienThoai").value("0987654321"));
        sua("toi", yeuCau).andExpect(status().isOk());
        assertThat(jdbc.queryForList("SELECT CHI_TIET FROM NHAT_KY_THAO_TAC WHERE THAO_TAC = 'PROFILE_UPDATE'", String.class))
                .containsExactly("email,soDienThoai");
    }

    @Test
    void updateContact_rejectsBadInputAndSomeoneElsesEmail() throws Exception {
        sua("toi", Map.of("email", "sai", "soDienThoai", "123")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.email").exists()).andExpect(jsonPath("$.fields.soDienThoai").exists());
        sua("toi", Map.of("email", "TRAN.THI.BINH@example.vn", "soDienThoai", "0987654321"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("MSG-E022"));
    }

    @Test
    void changePassword_rejectsThenSucceeds_andRevokesEverySession() throws Exception {
        doiMatKhau("Sai@12345", MOI).andExpect(status().isBadRequest()).andExpect(jsonPath("$.fields.matKhauHienTai").exists());
        doiMatKhau(MAT_KHAU, "yeu").andExpect(status().isBadRequest()).andExpect(jsonPath("$.fields.matKhauMoi").exists());
        doiMatKhau(MAT_KHAU, MAT_KHAU).andExpect(status().isBadRequest()).andExpect(jsonPath("$.fields.matKhauMoi").exists());
        assertThat(dem("SELECT count(*) FROM PHIEN_DANG_NHAP")).isPositive();
        doiMatKhau(MAT_KHAU, MOI).andExpect(status().isNoContent());
        assertThat(dem("SELECT count(*) FROM PHIEN_DANG_NHAP")).isZero();
        assertThat(dem("SELECT count(*) FROM NHAT_KY_THAO_TAC WHERE THAO_TAC = 'PASSWORD_CHANGE'")).isEqualTo(1);
        dangNhap(MAT_KHAU).andExpect(status().isUnauthorized());
        dangNhap(MOI).andExpect(status().isOk());
    }

    @Test
    void changePassword_locksAfterFiveWrongCurrentPasswords() throws Exception {
        for (int lan = 0; lan < 5; lan++) doiMatKhau("Sai@12345", MOI).andExpect(status().isBadRequest());
        doiMatKhau(MAT_KHAU, MOI).andExpect(status().isTooManyRequests());
    }

    // Một transaction khác đang đổi mật khẩu (chưa commit) thì sửa liên hệ không được ghi đè lại giá trị cũ.
    @Test
    void updateContact_doesNotOverwriteConcurrentPasswordChange() {
        var suaSongSong = giaoDich.execute(trangThai -> {
            jdbc.update("UPDATE NGUOI_DUNG SET MAT_KHAU_BAM = 'moi-doi' WHERE TEN_DANG_NHAP = ?", TEN);
            var viec = CompletableFuture.runAsync(() -> {
                try {
                    sua("toi", Map.of("email", "song.song@example.vn", "soDienThoai", "0987654321")).andExpect(status().isOk());
                } catch (Exception e) {
                    throw new IllegalStateException(e);
                }
            });
            try {
                Thread.sleep(700); // chờ request đọc xong dòng và bị chặn bởi khóa
            } catch (InterruptedException e) {
                throw new IllegalStateException(e);
            }
            return viec;
        });
        suaSongSong.join();
        assertThat(jdbc.queryForObject("SELECT MAT_KHAU_BAM FROM NGUOI_DUNG WHERE TEN_DANG_NHAP = ?", String.class, TEN))
                .isEqualTo("moi-doi");
    }

    @Test
    void lockedAccount_cannotLoginNorChangeAnything() throws Exception {
        jdbc.update("UPDATE NGUOI_DUNG SET TRANG_THAI = 'LOCKED' WHERE TEN_DANG_NHAP = ?", TEN);
        try {
            dangNhap(MAT_KHAU).andExpect(status().isForbidden());
            doiMatKhau(MAT_KHAU, MOI).andExpect(status().isUnauthorized());
        } finally {
            jdbc.update("UPDATE NGUOI_DUNG SET TRANG_THAI = 'ACTIVE' WHERE TEN_DANG_NHAP = ?", TEN);
        }
    }

    @Test
    void updateAndChangePassword_requireLogin() throws Exception {
        token = "khong-phai-token";
        sua("toi", Map.of()).andExpect(status().isUnauthorized());
        doiMatKhau(MAT_KHAU, MOI).andExpect(status().isUnauthorized());
    }
}
