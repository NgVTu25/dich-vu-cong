/** Kiểm thử tích hợp API duyệt tài khoản người dân trên officer-api (API-OFF-005). */
package vn.tthc.officer.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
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
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import vn.tthc.officer.repo.NguoiDungRepository;
import vn.tthc.officer.security.JwtService;
import vn.tthc.officer.test.PostgresTestcontainer;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestcontainer.class)
@ActiveProfiles("test")
class TaiKhoanCongDanApiTest {

    static final String CCCD_CO_DU_LIEU_DAN_CU = "079199200001";
    static final String NGUOI_DUNG_HE_THONG = "251443e3-c1c9-439a-9581-b21f6bfdaf10";
    static final String HO_GIA_DINH_002 = "22222222-2222-4222-8222-000000000002";

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;
    @Autowired JwtService jwt;
    @Autowired NguoiDungRepository nguoiDungRepository;

    String tokenCanBo;

    @BeforeEach
    void chuanBi() throws Exception {
        xoaDuLieuThu();
        tokenCanBo = layTokenCanBo();
    }

    @AfterEach
    void donDep() {
        xoaDuLieuThu();
    }

    void xoaDuLieuThu() {
        jdbc.update("DELETE FROM NGUOI_DUNG WHERE VAI_TRO = 'CITIZEN' "
                + "AND TEN_DANG_NHAP NOT IN ('001090000001', '001090000002')");
        jdbc.update("DELETE FROM THANH_VIEN_HO WHERE SO_CCCD LIKE '0791992%'");
        jdbc.update("DELETE FROM CONG_DAN WHERE SO_CCCD LIKE '0791992%'");
    }

    String layTokenCanBo() throws Exception {
        String phanHoi = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"canbo1\",\"password\":\"Canbo@123\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return "Bearer " + json.readTree(phanHoi).get("accessToken").asString();
    }

    String layTokenCongDan() {
        return "Bearer " + jwt.phatHanh(nguoiDungRepository.findByTenDangNhap("001090000001").orElseThrow()).value();
    }

    UUID taoTaiKhoanCongDan(String soCccd, String hoTen, String trangThai, Instant ngayTao) {
        return taoTaiKhoanCongDan(soCccd, soCccd, hoTen, trangThai, ngayTao);
    }

    UUID taoTaiKhoanCongDan(String tenDangNhap, String soCccd, String hoTen, String trangThai, Instant ngayTao) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO NGUOI_DUNG (ID, TEN_DANG_NHAP, MAT_KHAU_BAM, HO_TEN, VAI_TRO, SO_CCCD, EMAIL, SO_DIEN_THOAI,
                                        MA_TINH, TEN_TINH, MA_XA, TEN_XA, DIA_CHI_CHI_TIET,
                                        NGAY_TAO, NGUOI_TAO, NGAY_SUA, NGUOI_SUA, TRANG_THAI)
                VALUES (?, ?, '$2a$10$Z0PsTisNQNcm5q8aqauMve8i3W1xeYiwGzYLzuCBHbOwgMBVOvGbu', ?, 'CITIZEN', ?, ?,
                        '0912345678', 1, 'Thành phố Hà Nội', 8, 'Phường Ngọc Hà', 'Số 7 phố Đội Cấn', ?, ?, ?, ?, ?)""",
                id, tenDangNhap, hoTen, soCccd, tenDangNhap + "@example.com",
                Timestamp.from(ngayTao), id, Timestamp.from(ngayTao), id, trangThai);
        return id;
    }

    void themDuLieuDanCu() {
        jdbc.update("""
                INSERT INTO CONG_DAN (SO_CCCD, HO_TEN, NGAY_SINH, GIOI_TINH, SO_DIEN_THOAI, MA_TINH_HIEN_TAI,
                    TEN_TINH_HIEN_TAI, MA_XA_HIEN_TAI, TEN_XA_HIEN_TAI, DIA_CHI_HIEN_TAI,
                    EMAIL, NGUOI_TAO, NGUOI_SUA)
                VALUES (?, 'Trần Thị Bình', '1994-11-02', 'NU', '0999999999', 1, 'Thành phố Hà Nội', 8, 'Phường Ngọc Hà',
                        'Số 7 phố Đội Cấn', 'khac@example.com', ?, ?)""",
                CCCD_CO_DU_LIEU_DAN_CU, UUID.fromString(NGUOI_DUNG_HE_THONG), UUID.fromString(NGUOI_DUNG_HE_THONG));
        jdbc.update("""
                INSERT INTO THANH_VIEN_HO (ID, ID_HO_GIA_DINH, SO_CCCD, QUAN_HE_VOI_CHU_HO, NGAY_VAO_HO,
                    DANG_CU_TRU, NGUOI_TAO, NGUOI_SUA)
                VALUES (gen_random_uuid(), ?, ?, 'CON', '2020-01-01', TRUE, ?, ?)""",
                UUID.fromString(HO_GIA_DINH_002), CCCD_CO_DU_LIEU_DAN_CU, UUID.fromString(NGUOI_DUNG_HE_THONG), UUID.fromString(NGUOI_DUNG_HE_THONG));
    }

    JsonNode layJson(String url, Object... thamSo) throws Exception {
        return json.readTree(mvc.perform(get(url, thamSo).header("Authorization", tokenCanBo))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
    }

    static List<String> layHoTen(JsonNode danhSach) {
        List<String> hoTen = new ArrayList<>();
        danhSach.forEach(dong -> hoTen.add(dong.get("fullName").asString()));
        return hoTen;
    }

    @Test
    void UT_096_danhSachChoDuyet_cuNhatTruoc() throws Exception {
        themDuLieuDanCu();
        UUID taiKhoanA = taoTaiKhoanCongDan(CCCD_CO_DU_LIEU_DAN_CU, "Người A", "PENDING",
                Instant.parse("2026-12-16T01:00:00Z"));
        UUID taiKhoanB = taoTaiKhoanCongDan("079199200002", "Người B", "PENDING",
                Instant.parse("2026-12-16T02:00:00Z"));
        JsonNode danhSach = layJson("/api/tai-khoan-cong-dan").get("items");
        assertThat(danhSach).hasSize(2);
        assertThat(danhSach.get(0).get("id").asString()).isEqualTo(taiKhoanA.toString());
        assertThat(danhSach.get(1).get("id").asString()).isEqualTo(taiKhoanB.toString());
        assertThat(danhSach.get(0).get("inRegistry").asBoolean()).isTrue();
        assertThat(danhSach.get(1).get("inRegistry").asBoolean()).isFalse();
    }

    @Test
    void UT_097_locTaiKhoanDaDuyet() throws Exception {
        JsonNode ketQua = json.readTree(mvc.perform(get("/api/tai-khoan-cong-dan").header("Authorization", tokenCanBo)
                .param("status", "ACTIVE")).andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertThat(layHoTen(ketQua.get("items"))).contains("Nguyễn Văn An", "Trần Thị Bình")
                .doesNotContain("Lê Văn Cường");
    }

    @Test
    void UT_098_thamSoSai_traVe400_khongToken_traVe401() throws Exception {
        mvc.perform(get("/api/tai-khoan-cong-dan").header("Authorization", tokenCanBo)
                        .param("status", "X").param("size", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MSG-E006"))
                .andExpect(jsonPath("$.fields.status").exists())
                .andExpect(jsonPath("$.fields.size").exists());
        mvc.perform(get("/api/tai-khoan-cong-dan")).andExpect(status().isUnauthorized());
    }

    @Test
    void tokenCongDan_traVe403() throws Exception {
        String tokenCongDan = layTokenCongDan();

        mvc.perform(get("/api/tai-khoan-cong-dan").header("Authorization", tokenCongDan))
                .andExpect(status().isForbidden());
    }
}
