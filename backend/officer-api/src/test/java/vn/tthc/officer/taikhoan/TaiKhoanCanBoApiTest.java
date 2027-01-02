/** Kiểm thử tích hợp API-OFF-023..027 (F-OFF-008). */
package vn.tthc.officer.taikhoan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import vn.tthc.officer.test.PostgresTestcontainer;
import vn.tthc.officer.xacthuc.JwtService;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestcontainer.class)
@ActiveProfiles("test")
class TaiKhoanCanBoApiTest {

    static final String GOC = "/api/tai-khoan-can-bo";
    static final String MAT_KHAU = "Matkhau@123";
    static final String MAT_KHAU_MOI = "Matkhaumoi@456";

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;
    @Autowired JwtService jwt;
    @MockitoSpyBean PasswordEncoder passwordEncoder;
    @Autowired NguoiDungRepository nguoiDungRepository;
    @MockitoSpyBean NamedParameterJdbcTemplate jdbcCoTen;

    @BeforeEach
    @AfterEach
    void donDep() {
        jdbc.update("DELETE FROM NHAT_KY_THAO_TAC");
        jdbc.update("DELETE FROM PHIEN_DANG_NHAP");
        jdbc.update("DELETE FROM NGUOI_DUNG WHERE TEN_DANG_NHAP LIKE 'ut.%'");
    }

    String token(String tenDangNhap) {
        return "Bearer " + jwt.phatHanh(nguoiDungRepository.findByTenDangNhap(tenDangNhap).orElseThrow()).value();
    }

    UUID idCua(String tenDangNhap) {
        return nguoiDungRepository.findByTenDangNhap(tenDangNhap).orElseThrow().getMaNguoiDung();
    }

    ResultActions gui(String duongDan, Object than, String token) throws Exception {
        var yeuCau = post(duongDan).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(than));
        return mvc.perform(token == null ? yeuCau : yeuCau.header("Authorization", token));
    }

    ResultActions goi(String duongDan, Object than) throws Exception {
        return gui(GOC + duongDan, than, token("admin"));
    }

    Map<String, String> yeuCauTao(String tenDangNhap, String matKhau) {
        Map<String, String> yeuCau = new LinkedHashMap<>();
        yeuCau.put("tenDangNhap", tenDangNhap);
        yeuCau.put("hoTen", "Cán bộ Kiểm Thử");
        yeuCau.put("donVi", "Đơn vị kiểm thử");
        yeuCau.put("matKhau", matKhau);
        return yeuCau;
    }

    UUID taoCanBo(String tenDangNhap) throws Exception {
        goi("", yeuCauTao(tenDangNhap, MAT_KHAU)).andExpect(status().isNoContent());
        return idCua(tenDangNhap);
    }

    ResultActions dangNhap(String tenDangNhap, String matKhau) throws Exception {
        return gui("/api/xac-thuc/dang-nhap", Map.of("tenDangNhap", tenDangNhap, "matKhau", matKhau), null);
    }

    String tokenLamMoi(String tenDangNhap) throws Exception {
        return json.readTree(dangNhap(tenDangNhap, MAT_KHAU).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString()).get("tokenLamMoi").asString();
    }

    String cot(String ten, UUID id) {
        return jdbc.queryForObject("SELECT " + ten + "::text FROM NGUOI_DUNG WHERE ID = ?", String.class, id);
    }

    int demPhien(UUID id) {
        return jdbc.queryForObject("SELECT count(*) FROM PHIEN_DANG_NHAP WHERE ID_NGUOI_DUNG = ?", Integer.class, id);
    }

    List<String> nhatKy(UUID doiTuong) {
        return jdbc.queryForList("""
                SELECT THAO_TAC FROM NHAT_KY_THAO_TAC
                 WHERE ID_DOI_TUONG = ? AND ID_NGUOI_THUC_HIEN = ? AND CHI_TIET IS NULL""",
                String.class, doiTuong, idCua("admin"));
    }

    @Test
    void UT_280_danhSachChiCoCanBo_moiTruoc_khongCoMatKhau() throws Exception {
        taoCanBo("ut.mot");
        taoCanBo("ut.hai");
        String noiDung = mvc.perform(get(GOC + "?kichThuoc=2").header("Authorization", token("admin")))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        JsonNode ketQua = json.readTree(noiDung);
        int soCanBo = jdbc.queryForObject("SELECT count(*) FROM NGUOI_DUNG WHERE VAI_TRO = 'OFFICER'", Integer.class);

        assertThat(ketQua.get("tongSo").asInt()).isEqualTo(soCanBo);
        assertThat(ketQua.get("danhSach").size()).isEqualTo(2);
        assertThat(ketQua.get("danhSach").get(0).get("tenDangNhap").asString()).isEqualTo("ut.hai");
        assertThat(ketQua.get("danhSach").get(1).get("tenDangNhap").asString()).isEqualTo("ut.mot");
        assertThat(noiDung).doesNotContainIgnoringCase("matKhau").doesNotContain("$2a$");
    }

    @Test
    void UT_281_taoHopLe_dangNhapDuoc_coNhatKy() throws Exception {
        goi("", yeuCauTao("  UT.Moi ", MAT_KHAU)).andExpect(status().isNoContent());
        UUID id = idCua("ut.moi");

        assertThat(cot("VAI_TRO", id)).isEqualTo("OFFICER");
        assertThat(cot("TRANG_THAI", id)).isEqualTo("ACTIVE");
        assertThat(cot("NGUOI_TAO", id)).isEqualTo(idCua("admin").toString());
        assertThat(passwordEncoder.matches(MAT_KHAU, cot("MAT_KHAU_BAM", id))).isTrue();
        dangNhap("ut.moi", MAT_KHAU).andExpect(status().isOk());
        assertThat(nhatKy(id)).containsExactly("ACCOUNT_CREATE");
    }

    @Test
    void UT_282_duLieuSai_khongTaoDong() throws Exception {
        int truoc = jdbc.queryForObject("SELECT count(*) FROM NGUOI_DUNG", Integer.class);

        goi("", Map.of()).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.tenDangNhap").exists())
                .andExpect(jsonPath("$.fields.hoTen").exists())
                .andExpect(jsonPath("$.fields.matKhau").exists())
                .andExpect(jsonPath("$.fields.donVi").doesNotExist());
        // Số CCCD là tên đăng nhập của người dân nên không được cấp cho cán bộ.
        for (String tenDangNhap : List.of("001090000999", "ab", "ut có dấu", "u" + "t".repeat(64))) {
            goi("", yeuCauTao(tenDangNhap, MAT_KHAU)).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.fields.tenDangNhap").exists());
        }
        for (String matKhau : List.of("Ab1", "matkhau123", "MATKHAU123", "Matkhauuu", "Mậtkhẩu123", "Aa1" + "x".repeat(70))) {
            goi("", yeuCauTao("ut.yeu", matKhau)).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.fields.matKhau")
                            .value(org.hamcrest.Matchers.startsWith("Mật khẩu phải từ 8")));
        }
        var quaDai = yeuCauTao("ut.dai", MAT_KHAU);
        quaDai.put("hoTen", "a".repeat(151));
        quaDai.put("donVi", "a".repeat(151));
        goi("", quaDai).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.hoTen").exists())
                .andExpect(jsonPath("$.fields.donVi").exists());
        for (String truyVan : List.of("?trang=-1", "?kichThuoc=101", "?trang=x")) {
            mvc.perform(get(GOC + truyVan).header("Authorization", token("admin"))).andExpect(status().isBadRequest());
        }

        assertThat(jdbc.queryForObject("SELECT count(*) FROM NGUOI_DUNG", Integer.class)).isEqualTo(truoc);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM NHAT_KY_THAO_TAC WHERE THAO_TAC = 'ACCOUNT_CREATE'",
                Integer.class)).isZero();
    }

    @Test
    void UT_283_trungTenDangNhap() throws Exception {
        UUID id = taoCanBo("ut.trung");
        goi("", yeuCauTao("UT.TRUNG", MAT_KHAU_MOI)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MSG-E039"));
        assertThat(passwordEncoder.matches(MAT_KHAU, cot("MAT_KHAU_BAM", id))).isTrue();
        assertThat(nhatKy(id)).containsExactly("ACCOUNT_CREATE");
    }

    @Test
    void UT_284_285_286_khoaVaMoKhoa() throws Exception {
        UUID id = taoCanBo("ut.khoa");
        String phien = tokenLamMoi("ut.khoa");

        goi("/" + id + "/mo-khoa", Map.of()).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MSG-E041"));
        goi("/" + id + "/khoa", Map.of()).andExpect(status().isNoContent());

        assertThat(cot("TRANG_THAI", id)).isEqualTo("LOCKED");
        assertThat(demPhien(id)).isZero();
        gui("/api/xac-thuc/lam-moi", Map.of("tokenLamMoi", phien), null).andExpect(status().isUnauthorized());
        dangNhap("ut.khoa", MAT_KHAU).andExpect(status().isForbidden());
        goi("/" + id + "/khoa", Map.of()).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MSG-E041"));

        goi("/" + id + "/mo-khoa", Map.of()).andExpect(status().isNoContent());
        assertThat(cot("TRANG_THAI", id)).isEqualTo("ACTIVE");
        dangNhap("ut.khoa", MAT_KHAU).andExpect(status().isOk());
        assertThat(nhatKy(id)).containsExactlyInAnyOrder("ACCOUNT_CREATE", "ACCOUNT_LOCK", "ACCOUNT_UNLOCK");
    }

    @Test
    void moKhoa_xoaLuonKhoaTamDoDangNhapSai() throws Exception {
        UUID id = taoCanBo("ut.khoatam");
        for (int i = 0; i < 5; i++) dangNhap("ut.khoatam", "Sai@12345").andExpect(status().isUnauthorized());
        dangNhap("ut.khoatam", MAT_KHAU).andExpect(status().isTooManyRequests());

        goi("/" + id + "/khoa", Map.of()).andExpect(status().isNoContent());
        goi("/" + id + "/mo-khoa", Map.of()).andExpect(status().isNoContent());

        dangNhap("ut.khoatam", MAT_KHAU).andExpect(status().isOk());
    }

    @Test
    void UT_287_datLaiMatKhau_xoaPhienVaBoDem() throws Exception {
        UUID id = taoCanBo("ut.datlai");
        tokenLamMoi("ut.datlai");
        for (int i = 0; i < 5; i++) dangNhap("ut.datlai", "Sai@12345").andExpect(status().isUnauthorized());
        dangNhap("ut.datlai", MAT_KHAU).andExpect(status().isTooManyRequests());
        assertThat(demPhien(id)).isEqualTo(1);

        goi("/" + id + "/dat-lai-mat-khau", Map.of("matKhau", MAT_KHAU_MOI)).andExpect(status().isNoContent());

        assertThat(demPhien(id)).isZero();
        assertThat(cot("SO_LAN_DANG_NHAP_SAI", id)).isEqualTo("0");
        assertThat(cot("KHOA_DANG_NHAP_DEN", id)).isNull();
        dangNhap("ut.datlai", MAT_KHAU).andExpect(status().isUnauthorized());
        dangNhap("ut.datlai", MAT_KHAU_MOI).andExpect(status().isOk());
        assertThat(nhatKy(id)).containsExactlyInAnyOrder("ACCOUNT_CREATE", "PASSWORD_RESET");
    }

    /** Quản trị khóa hoặc đặt lại mật khẩu đúng lúc cán bộ đang đăng nhập bằng mật khẩu cũ. */
    @ParameterizedTest
    @ValueSource(strings = {"TRANG_THAI = 'LOCKED'", "MAT_KHAU_BAM = 'da-doi'"})
    void taiKhoanDoiGiuaLucDangNhap_khongTaoPhien(String thayDoi) throws Exception {
        UUID id = taoCanBo("ut.songsong");
        doAnswer(goi -> {
            Object dung = goi.callRealMethod();
            jdbc.update("UPDATE NGUOI_DUNG SET " + thayDoi + " WHERE ID = ?", id);
            return dung;
        }).when(passwordEncoder).matches(eq(MAT_KHAU), anyString());

        dangNhap("ut.songsong", MAT_KHAU).andExpect(status().isUnauthorized());

        assertThat(demPhien(id)).isZero();
    }

    @Test
    void UT_288_datLaiMatKhauYeu_khongDoiGi() throws Exception {
        UUID id = taoCanBo("ut.yeu");
        tokenLamMoi("ut.yeu");
        String bamCu = cot("MAT_KHAU_BAM", id);

        goi("/" + id + "/dat-lai-mat-khau", Map.of("matKhau", "yeu")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.matKhau").exists());
        goi("/" + id + "/dat-lai-mat-khau", Map.of()).andExpect(status().isBadRequest());

        assertThat(cot("MAT_KHAU_BAM", id)).isEqualTo(bamCu);
        assertThat(demPhien(id)).isEqualTo(1);
    }

    @Test
    void UT_289_khongTuKhoaMinh() throws Exception {
        UUID admin = idCua("admin");
        goi("/" + admin + "/khoa", Map.of()).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MSG-E040"));
        assertThat(cot("TRANG_THAI", admin)).isEqualTo("ACTIVE");
    }

    @Test
    void UT_290_dichKhongPhaiCanBo_404() throws Exception {
        UUID congDan = idCua("001090000001");
        String bamCu = cot("MAT_KHAU_BAM", congDan);
        for (String id : List.of(congDan.toString(), UUID.randomUUID().toString(), "khong-phai-uuid")) {
            for (String thaoTac : List.of("khoa", "mo-khoa", "dat-lai-mat-khau")) {
                goi("/" + id + "/" + thaoTac, Map.of("matKhau", MAT_KHAU_MOI)).andExpect(status().isNotFound());
            }
        }
        goi("/" + idCua("admin") + "/dat-lai-mat-khau", Map.of("matKhau", MAT_KHAU_MOI))
                .andExpect(status().isNotFound());
        assertThat(cot("TRANG_THAI", congDan)).isEqualTo("ACTIVE");
        assertThat(cot("MAT_KHAU_BAM", congDan)).isEqualTo(bamCu);
    }

    @Test
    void UT_291_chiAdmin() throws Exception {
        UUID id = idCua("canbo1");
        for (String nguoiDung : new String[] {"canbo1", "001090000001", null}) {
            String token = nguoiDung == null ? null : token(nguoiDung);
            var mong = token == null ? status().isUnauthorized() : status().isForbidden();
            var xem = get(GOC);
            mvc.perform(token == null ? xem : xem.header("Authorization", token)).andExpect(mong);
            gui(GOC, yeuCauTao("ut.cam", MAT_KHAU), token).andExpect(mong);
            for (String thaoTac : List.of("khoa", "mo-khoa", "dat-lai-mat-khau")) {
                gui(GOC + "/" + id + "/" + thaoTac, Map.of("matKhau", MAT_KHAU_MOI), token).andExpect(mong);
            }
        }
        assertThat(cot("TRANG_THAI", id)).isEqualTo("ACTIVE");
        assertThat(nguoiDungRepository.findByTenDangNhap("ut.cam")).isEmpty();
    }

    @Test
    void UT_292_ghiNhatKyLoi_thiRollback() throws Exception {
        UUID id = taoCanBo("ut.loi");
        tokenLamMoi("ut.loi");
        doThrow(new DataAccessResourceFailureException("hỏng")).when(jdbcCoTen)
                .batchUpdate(contains("NHAT_KY_THAO_TAC"), any(SqlParameterSource[].class));

        goi("/" + id + "/khoa", Map.of()).andExpect(status().isInternalServerError());

        assertThat(cot("TRANG_THAI", id)).isEqualTo("ACTIVE");
        assertThat(demPhien(id)).isEqualTo(1);
    }
}
