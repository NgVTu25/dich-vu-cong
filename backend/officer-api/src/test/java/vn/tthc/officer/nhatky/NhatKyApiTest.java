/** Kiểm thử tích hợp API-OFF-020. */
package vn.tthc.officer.nhatky;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import vn.tthc.officer.taikhoan.NguoiDungRepository;
import vn.tthc.officer.xacthuc.JwtService;
import vn.tthc.officer.test.PostgresTestcontainer;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestcontainer.class)
@ActiveProfiles("test")
class NhatKyApiTest {

    static final ZoneId GIO_VN = ZoneId.of("Asia/Ho_Chi_Minh");

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;
    @Autowired JwtService jwt;
    @Autowired NguoiDungRepository nguoiDungRepository;
    @MockitoSpyBean NamedParameterJdbcTemplate jdbcCoTen;

    UUID canBo;
    UUID congDan;

    @BeforeEach
    void chuanBi() {
        jdbc.update("DELETE FROM NHAT_KY_THAO_TAC");
        canBo = idCua("canbo1");
        congDan = idCua("001090000001");
    }

    @AfterEach
    void donDep() {
        jdbc.update("DELETE FROM NHAT_KY_THAO_TAC");
        jdbc.update("DELETE FROM HO_SO WHERE MA_HO_SO = 'HS-NKY-1'");
    }

    UUID idCua(String tenDangNhap) {
        return nguoiDungRepository.findByTenDangNhap(tenDangNhap).orElseThrow().getMaNguoiDung();
    }

    String token(String tenDangNhap) {
        return "Bearer " + jwt.phatHanh(nguoiDungRepository.findByTenDangNhap(tenDangNhap).orElseThrow()).value();
    }

    void them(Instant thoiDiem, String thaoTac, UUID nguoi, String loai, UUID doiTuong) {
        jdbc.update("""
                INSERT INTO NHAT_KY_THAO_TAC (ID, THOI_DIEM, THAO_TAC, ID_NGUOI_THUC_HIEN, LOAI_DOI_TUONG, ID_DOI_TUONG)
                VALUES (gen_random_uuid(), ?, ?, ?, ?, ?)""", Timestamp.from(thoiDiem), thaoTac, nguoi, loai, doiTuong);
    }

    JsonNode lay(String truyVan) throws Exception {
        return json.readTree(mvc.perform(get("/api/nhat-ky" + truyVan).header("Authorization", token("admin")))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
    }

    /** Mỗi loại thao tác một dòng cán bộ xem tài khoản công dân, thêm 1 dòng đăng nhập sai không rõ ai và 1 dòng xem hồ sơ. */
    void themDuLoai() {
        UUID hoSo = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO HO_SO (ID, MA_HO_SO, ID_THU_TUC, ID_NGUOI_NOP, TRANG_THAI, DU_LIEU_TO_KHAI,
                                   PHIEN_BAN_BIEU_MAU, NGAY_NOP, HAN_GIAI_QUYET, NGUOI_TAO, NGUOI_SUA)
                SELECT ?, 'HS-NKY-1', t.ID, ?, 'SUBMITTED', '{}'::jsonb, t.PHIEN_BAN, now(), now()::date + 3, ?, ?
                  FROM THU_TUC t WHERE t.MA_THU_TUC = 'TAM_TRU'""", hoSo, congDan, congDan, congDan);
        Instant goc = Instant.now().minusSeconds(60);
        int i = 0;
        for (ThaoTac t : ThaoTac.values()) them(goc.plusSeconds(i++), t.name(), canBo, "ACCOUNT", congDan);
        them(goc.plusSeconds(i++), "LOGIN_FAILED", null, null, null);
        them(goc.plusSeconds(i++), "APPLICATION_VIEW", canBo, "APPLICATION", hoSo);
        them(goc.plusSeconds(i), "ACCOUNT_VIEW", canBo, "ACCOUNT", UUID.randomUUID());
    }

    @Test
    void UT_255_macDinh_moiNhatTruocKemTen() throws Exception {
        themDuLoai();
        String hoTenCanBo = jdbc.queryForObject("SELECT HO_TEN FROM NGUOI_DUNG WHERE ID = ?", String.class, canBo);

        JsonNode ketQua = lay("");
        JsonNode dong = ketQua.get("danhSach");

        assertThat(ketQua.get("tongSo").asInt()).isEqualTo(ThaoTac.values().length + 3);
        assertThat(dong.get(0).get("tenDoiTuong").isNull()).isTrue(); // tài khoản không còn
        assertThat(dong.get(0).get("tenNguoiThucHien").asString()).isEqualTo(hoTenCanBo);
        assertThat(dong.get(0).get("vaiTroNguoiThucHien").asString()).isEqualTo("OFFICER");
        assertThat(dong.get(1).get("tenDoiTuong").asString()).isEqualTo("HS-NKY-1");
        assertThat(dong.get(2).get("tenNguoiThucHien").isNull()).isTrue();
        assertThat(dong.get(2).get("tenDoiTuong").isNull()).isTrue();
        assertThat(ketQua.toString()).doesNotContain("001090000001");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM NHAT_KY_THAO_TAC", Integer.class)).isEqualTo(ThaoTac.values().length + 3);
    }

    @Test
    void UT_256_locTheoNguoiVaThaoTac() throws Exception {
        themDuLoai();
        String hoTenCongDan = jdbc.queryForObject("SELECT HO_TEN FROM NGUOI_DUNG WHERE ID = ?", String.class, congDan);

        assertThat(lay("?nguoi=canbo1").get("tongSo").asInt()).isEqualTo(ThaoTac.values().length + 2);
        JsonNode theoTen = json.readTree(mvc.perform(get("/api/nhat-ky").param("nguoi", hoTenCongDan.substring(2).toUpperCase())
                        .header("Authorization", token("admin")))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertThat(theoTen.get("tongSo").asInt()).isEqualTo(ThaoTac.values().length);
        assertThat(lay("?nguoi=001090000001").get("tongSo").asInt()).isZero();
        assertThat(lay("?nguoi=%25").get("tongSo").asInt()).isZero();
        assertThat(lay("?thaoTac=LOGIN_FAILED").get("tongSo").asInt()).isEqualTo(2);
        JsonNode ghep = lay("?nguoi=canbo1&thaoTac=LOGIN_FAILED");
        assertThat(ghep.get("tongSo").asInt()).isEqualTo(1);
        assertThat(ghep.get("danhSach").get(0).get("thaoTac").asString()).isEqualTo("LOGIN_FAILED");
    }

    @Test
    void UT_257_thamSoSai_400DuCacTruong() throws Exception {
        Map<String, String> truongHop = Map.of(
                "nguoi=" + "a".repeat(101), "nguoi", "thaoTac=ABC", "thaoTac", "tuNgay=2026-02-30", "tuNgay",
                "denNgay=28/12/2026", "denNgay", "tuNgay=2026-12-28&denNgay=2026-12-27", "denNgay",
                "trang=-1", "trang", "kichThuoc=101", "kichThuoc", "tuNgay=1999-01-01", "tuNgay");
        for (var th : truongHop.entrySet()) {
            mvc.perform(get("/api/nhat-ky?" + th.getKey()).header("Authorization", token("admin")))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("MSG-E006"))
                    .andExpect(jsonPath("$.fields." + th.getValue()).exists());
        }
        mvc.perform(get("/api/nhat-ky?thaoTac=ABC&trang=-1&kichThuoc=0").header("Authorization", token("admin")))
                .andExpect(jsonPath("$.fields.thaoTac").exists()).andExpect(jsonPath("$.fields.trang").exists())
                .andExpect(jsonPath("$.fields.kichThuoc").exists());
        mvc.perform(get("/api/nhat-ky?tuNgay=2026-12-28&denNgay=2026-12-27").header("Authorization", token("admin")))
                .andExpect(jsonPath("$.fields.denNgay").value("Đến ngày không được trước Từ ngày."));
    }

    @Test
    void UT_258_khongPhaiAdmin_biChan() throws Exception {
        assertThat(mvc.perform(get("/api/nhat-ky")).andExpect(status().isUnauthorized())
                .andReturn().getResponse().getContentAsString()).isEmpty();
        assertThat(mvc.perform(get("/api/nhat-ky").header("Authorization", token("canbo1")))
                .andExpect(status().isForbidden()).andReturn().getResponse().getContentAsString()).isEmpty();
    }

    @Test
    void UT_259_ranhGioiNgayGioVnVaPhanTrang() throws Exception {
        LocalDate ngay = LocalDate.now(GIO_VN).minusDays(2);
        Instant nuaDem = ngay.plusDays(1).atStartOfDay(GIO_VN).toInstant();
        them(nuaDem.minusSeconds(1), "LOGIN_SUCCESS", canBo, "ACCOUNT", canBo);
        them(nuaDem, "LOGIN_FAILED", null, null, null);
        String mot = "?tuNgay=%s&denNgay=%s";
        assertThat(lay(mot.formatted(ngay, ngay)).get("danhSach").get(0).get("thaoTac").asString()).isEqualTo("LOGIN_SUCCESS");
        assertThat(lay(mot.formatted(ngay, ngay)).get("tongSo").asInt()).isEqualTo(1);
        assertThat(lay(mot.formatted(ngay.plusDays(1), ngay.plusDays(1))).get("danhSach").get(0).get("thaoTac").asString())
                .isEqualTo("LOGIN_FAILED");

        jdbc.update("DELETE FROM NHAT_KY_THAO_TAC");
        for (int i = 0; i < 21; i++) them(nuaDem, "LOGIN_FAILED", null, null, null);
        List<String> ids = new ArrayList<>();
        lay("?trang=0").get("danhSach").forEach(d -> ids.add(d.get("id").asString()));
        lay("?trang=1").get("danhSach").forEach(d -> ids.add(d.get("id").asString()));
        assertThat(ids).hasSize(21).doesNotHaveDuplicates();
        JsonNode trangXa = lay("?trang=99");
        assertThat(trangXa.get("danhSach")).isEmpty();
        assertThat(trangXa.get("tongSo").asInt()).isEqualTo(21);
    }

    @Test
    void UT_260_loiCsdl_khongLoNoiDung() throws Exception {
        String admin = token("admin");
        for (var th : Map.of(new QueryTimeoutException("loi-bi-mat"), 503,
                new DataAccessResourceFailureException("loi-bi-mat"), 500).entrySet()) {
            doThrow(th.getKey()).when(jdbcCoTen).query(anyString(), anyMap(), any(RowMapper.class));
            String than = mvc.perform(get("/api/nhat-ky").header("Authorization", admin))
                    .andExpect(status().is(th.getValue())).andExpect(jsonPath("$.code").value("MSG-E999"))
                    .andReturn().getResponse().getContentAsString();
            assertThat(than).doesNotContain("loi-bi-mat");
        }
    }
}
