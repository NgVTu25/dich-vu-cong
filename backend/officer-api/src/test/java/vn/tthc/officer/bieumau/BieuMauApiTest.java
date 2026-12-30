/* API phiên bản biểu mẫu trên PostgreSQL thật (UT-189..UT-195, UT-203..UT-210, UT-214..UT-216, UT-193). */
package vn.tthc.officer.bieumau;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.ObjectMapper;
import vn.tthc.officer.taikhoan.NguoiDungRepository;
import vn.tthc.officer.xacthuc.JwtService;
import vn.tthc.officer.test.PostgresTestcontainer;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestcontainer.class)
@ActiveProfiles("test")
class BieuMauApiTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;
    @Autowired JwtService jwt;
    @Autowired NguoiDungRepository nguoiDungRepository;
    @MockitoSpyBean NamedParameterJdbcTemplate namedJdbc;

    private List<Map<String, Object>> thuTucGoc;
    private List<Map<String, Object>> phienBanGoc;

    @BeforeEach
    void chup() {
        thuTucGoc = jdbc.queryForList("SELECT ID, PHIEN_BAN, BIEU_MAU_JSON::text AS JSON, ANH_XA_DIEN_SAN::text AS ANH_XA, "
                + "NGAY_SUA, NGUOI_SUA FROM THU_TUC");
        phienBanGoc = jdbc.queryForList("SELECT ID, TRANG_THAI, NGAY_SUA, NGUOI_SUA FROM BIEU_MAU_THU_TUC");
    }

    /** Các lớp test dùng chung CSDL nên trả thủ tục và phiên bản về như cũ. */
    @AfterEach
    void traLai() {
        jdbc.update("DELETE FROM NHAT_KY_THAO_TAC WHERE LOAI_DOI_TUONG = 'FORM'");
        List<Object> id = phienBanGoc.stream().map(d -> d.get("id")).toList();
        jdbc.update("DELETE FROM BIEU_MAU_THU_TUC WHERE ID NOT IN ("
                + String.join(",", id.stream().map(i -> "'" + i + "'").toList()) + ")");
        jdbc.update("UPDATE BIEU_MAU_THU_TUC SET TRANG_THAI = 'ARCHIVED' WHERE TRANG_THAI = 'ACTIVE'");
        for (var d : phienBanGoc) {
            jdbc.update("UPDATE BIEU_MAU_THU_TUC SET TRANG_THAI = ?, NGAY_SUA = ?, NGUOI_SUA = ? WHERE ID = ?",
                    d.get("trang_thai"), d.get("ngay_sua"), d.get("nguoi_sua"), d.get("id"));
        }
        for (var t : thuTucGoc) {
            jdbc.update("UPDATE THU_TUC SET PHIEN_BAN = ?, BIEU_MAU_JSON = ?::jsonb, ANH_XA_DIEN_SAN = ?::jsonb, "
                            + "NGAY_SUA = ?, NGUOI_SUA = ?, PHIEN_BAN_DA_XOA = NULL WHERE ID = ?",
                    t.get("phien_ban"), t.get("json"), t.get("anh_xa"), t.get("ngay_sua"), t.get("nguoi_sua"), t.get("id"));
        }
    }

    private String bearer(String ten) {
        return "Bearer " + jwt.phatHanh(nguoiDungRepository.findByTenDangNhap(ten).orElseThrow()).value();
    }

    private ResultActions xem(String duongDan) throws Exception {
        return mvc.perform(get(duongDan).header("Authorization", bearer("admin")));
    }

    private ResultActions luu(String maThuTuc, String than) throws Exception {
        return mvc.perform(post("/api/thu-tuc/{ma}/phien-ban", maThuTuc).header("Authorization", bearer("admin"))
                .contentType(MediaType.APPLICATION_JSON).content(than));
    }

    private ResultActions kichHoat(String maThuTuc, Object phienBan) throws Exception {
        return mvc.perform(post("/api/thu-tuc/{ma}/phien-ban/{pb}/kich-hoat", maThuTuc, phienBan)
                .header("Authorization", bearer("admin")));
    }

    private ResultActions xoa(String ten, Object phienBan) throws Exception {
        return mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .delete("/api/thu-tuc/{ma}/phien-ban/{pb}", "TAM_TRU", phienBan).header("Authorization", bearer(ten)));
    }

    private List<String> nhatKyCua(int phienBan) {
        return jdbc.queryForList("SELECT THAO_TAC FROM NHAT_KY_THAO_TAC WHERE LOAI_DOI_TUONG = 'FORM' AND CHI_TIET = ? "
                + "ORDER BY THOI_DIEM", String.class, "TAM_TRU v" + phienBan);
    }

    @Test
    void UT_265_luuVaKichHoat_ghiNhatKy() throws Exception {
        jdbc.update("DELETE FROM NHAT_KY_THAO_TAC");
        int moi = luuNhap("TAM_TRU", bieuMau("TAM_TRU"));
        kichHoat("TAM_TRU", moi).andExpect(status().isNoContent());
        kichHoat("TAM_TRU", moi).andExpect(status().isNoContent()); // đã ACTIVE: không ghi thêm
        org.assertj.core.api.Assertions.assertThat(nhatKyCua(moi)).containsExactly("FORM_SAVE", "FORM_ACTIVATE");
    }

    @Test
    void UT_266_xoaBanNhap_204VaGhiNhatKy() throws Exception {
        jdbc.update("DELETE FROM NHAT_KY_THAO_TAC");
        int moi = luuNhap("TAM_TRU", bieuMau("TAM_TRU"));
        xoa("admin", moi).andExpect(status().isNoContent());
        xem("/api/thu-tuc/TAM_TRU/phien-ban/" + moi).andExpect(status().isNotFound());
        xoa("admin", moi).andExpect(status().isNotFound());
        org.assertj.core.api.Assertions.assertThat(nhatKyCua(moi)).containsExactly("FORM_SAVE", "FORM_DELETE");
    }

    @Test
    void UT_267_xoaBanDangApDungHoacLuuTru_409() throws Exception {
        int cu = phienBan("TAM_TRU");
        xoa("admin", cu).andExpect(status().isConflict());
        kichHoat("TAM_TRU", luuNhap("TAM_TRU", bieuMau("TAM_TRU"))).andExpect(status().isNoContent());
        xoa("admin", cu).andExpect(status().isConflict());
        org.assertj.core.api.Assertions.assertThat(trangThai("TAM_TRU", cu)).isEqualTo("ARCHIVED");
    }

    @Test
    void UT_268_xoa_canBoKhongDuocPhep403() throws Exception {
        int moi = luuNhap("TAM_TRU", bieuMau("TAM_TRU"));
        xoa("canbo1", moi).andExpect(status().isForbidden());
        org.assertj.core.api.Assertions.assertThat(trangThai("TAM_TRU", moi)).isEqualTo("DRAFT");
    }

    @Test
    void UT_269_xoaNhapMoiNhat_khongCapLaiSo() throws Exception {
        int moi = luuNhap("TAM_TRU", bieuMau("TAM_TRU"));
        xoa("admin", moi).andExpect(status().isNoContent());
        org.assertj.core.api.Assertions.assertThat(luuNhap("TAM_TRU", bieuMau("TAM_TRU"))).isEqualTo(moi + 1);
    }

    private String bieuMau(String maThuTuc) {
        return jdbc.queryForObject("SELECT BIEU_MAU_JSON::text FROM THU_TUC WHERE MA_THU_TUC = ?", String.class, maThuTuc);
    }

    private int phienBan(String maThuTuc) {
        return jdbc.queryForObject("SELECT PHIEN_BAN FROM THU_TUC WHERE MA_THU_TUC = ?", Integer.class, maThuTuc);
    }

    private String trangThai(String maThuTuc, int phienBan) {
        return jdbc.queryForObject("""
                SELECT b.TRANG_THAI FROM BIEU_MAU_THU_TUC b JOIN THU_TUC t ON t.ID = b.ID_THU_TUC
                 WHERE t.MA_THU_TUC = ? AND b.PHIEN_BAN = ?""", String.class, maThuTuc, phienBan);
    }

    /** Lưu một biểu mẫu thành bản nháp mới, trả số phiên bản. */
    private int luuNhap(String maThuTuc, String bieuMau) throws Exception {
        String than = luu(maThuTuc, "{\"bieuMau\":" + bieuMau + "}").andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(than).get("phienBan").asInt();
    }

    private static String chiGom(String... khoa) {
        return "{\"components\":[" + String.join(",",
                java.util.Arrays.stream(khoa).map(k -> "{\"type\":\"textfield\",\"key\":\"" + k + "\"}").toList()) + "]}";
    }

    private int soDong() { return jdbc.queryForObject("SELECT count(*) FROM BIEU_MAU_THU_TUC", Integer.class); }

    @Test
    void UT_189_list_activeProceduresWithVersionsNewestFirst() throws Exception {
        int nhap = luuNhap("GPLX", bieuMau("GPLX"));
        xem("/api/thu-tuc").andExpect(status().isOk())
                .andExpect(jsonPath("$[*].maThuTuc", org.hamcrest.Matchers.contains("GPLX", "TAM_TRU", "TAM_VANG", "THUONG_TRU")))
                .andExpect(jsonPath("$[0].danhSachPhienBan[0].phienBan").value(nhap))
                .andExpect(jsonPath("$[0].danhSachPhienBan[0].trangThai").value("DRAFT"))
                .andExpect(jsonPath("$[0].danhSachPhienBan[0].tenNguoiTao").value("Quản trị hệ thống"))
                .andExpect(jsonPath("$[0].danhSachPhienBan[0].ngayTao").exists())
                .andExpect(jsonPath("$[0].danhSachPhienBan[1].trangThai").value("ACTIVE"))
                .andExpect(jsonPath("$[0].danhSachPhienBan[0].bieuMau").doesNotExist());
    }

    @Test
    void UT_190_version_returnsFormAsJson() throws Exception {
        xem("/api/thu-tuc/TAM_TRU/phien-ban/" + phienBan("TAM_TRU")).andExpect(status().isOk())
                .andExpect(jsonPath("$.trangThai").value("ACTIVE"))
                .andExpect(jsonPath("$.bieuMau.components").isArray());
    }

    @Test
    void UT_191_onlyAdmin() throws Exception {
        var yeuCau = List.of(get("/api/thu-tuc"), get("/api/thu-tuc/TAM_TRU/phien-ban/1"),
                post("/api/thu-tuc/TAM_TRU/phien-ban"), post("/api/thu-tuc/TAM_TRU/phien-ban/1/kich-hoat"));
        int truoc = soDong();
        for (var y : yeuCau) mvc.perform(y).andExpect(status().isUnauthorized());
        for (var y : yeuCau) mvc.perform(y.header("Authorization", bearer("canbo1"))).andExpect(status().isForbidden());
        assertThat(soDong()).isEqualTo(truoc);
    }

    @Test
    void UT_192_version_unknown_returns404() throws Exception {
        xem("/api/thu-tuc/KHONG_CO/phien-ban/1").andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Không tìm thấy thủ tục."));
        jdbc.update("UPDATE THU_TUC SET DANG_AP_DUNG = FALSE WHERE MA_THU_TUC = 'THUONG_TRU'");
        try {
            xem("/api/thu-tuc/THUONG_TRU/phien-ban/1").andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.message").value("Không tìm thấy thủ tục."));
        } finally {
            jdbc.update("UPDATE THU_TUC SET DANG_AP_DUNG = TRUE WHERE MA_THU_TUC = 'THUONG_TRU'");
        }
        for (String so : new String[] {"999", "0", "abc", "99999999999"}) {
            xem("/api/thu-tuc/TAM_TRU/phien-ban/" + so).andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.message").value("Không tìm thấy phiên bản biểu mẫu."));
        }
    }

    @Test
    void UT_193_readDbFailure() throws Exception {
        doThrow(new QueryTimeoutException("chi tiết bí mật")).when(namedJdbc)
                .query(contains("FROM THU_TUC t"), any(RowCallbackHandler.class));
        xem("/api/thu-tuc").andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.message").value("Hệ thống đang bận, vui lòng thử lại sau."));
        doThrow(new DataAccessResourceFailureException("chi tiết bí mật")).when(namedJdbc)
                .query(contains("FROM THU_TUC t"), any(RowCallbackHandler.class));
        xem("/api/thu-tuc").andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.message").value("Hệ thống đang bận, vui lòng thử lại sau."));
    }

    @Test
    void UT_194_save_createsDraft_withoutTouchingProcedure() throws Exception {
        for (String ma : new String[] {"TAM_TRU", "TAM_VANG", "GPLX", "THUONG_TRU"}) {
            int cu = phienBan(ma);
            String truoc = bieuMau(ma);
            assertThat(luuNhap(ma, truoc)).isEqualTo(cu + 1);
            assertThat(trangThai(ma, cu + 1)).isEqualTo("DRAFT");
            assertThat(phienBan(ma)).isEqualTo(cu);
            assertThat(bieuMau(ma)).isEqualTo(truoc);
        }
    }

    @Test
    void UT_195_save_badRequestAndUnknownProcedure() throws Exception {
        for (String than : new String[] {"{}", "{\"bieuMau\":null}"}) {
            luu("TAM_TRU", than).andExpect(status().isBadRequest()).andExpect(jsonPath("$.fields.bieuMau").exists());
        }
        luu("TAM_TRU", "không phải json").andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("MSG-E006"));
        luu("KHONG_CO", "{\"bieuMau\":" + chiGom("a") + "}").andExpect(status().isNotFound());
        jdbc.update("UPDATE THU_TUC SET DANG_AP_DUNG = FALSE WHERE MA_THU_TUC = 'THUONG_TRU'");
        try {
            luu("THUONG_TRU", "{\"bieuMau\":" + chiGom("a") + "}").andExpect(status().isNotFound());
        } finally {
            jdbc.update("UPDATE THU_TUC SET DANG_AP_DUNG = TRUE WHERE MA_THU_TUC = 'THUONG_TRU'");
        }
    }

    @Test
    void UT_203_concurrentSaves_getDifferentVersions() throws Exception {
        int cu = phienBan("GPLX");
        try (var chay = Executors.newFixedThreadPool(2)) {
            Callable<Integer> luuMot = () -> luuNhap("GPLX", chiGom("a"));
            var ketQua = chay.invokeAll(List.of(luuMot, luuMot));
            assertThat(List.of(ketQua.get(0).get(), ketQua.get(1).get())).containsExactlyInAnyOrder(cu + 1, cu + 2);
        }
    }

    @Test
    void UT_204_205_206_activate_thenRestoreOld() throws Exception {
        int cu = phienBan("TAM_TRU");
        String bieuMauCu = bieuMau("TAM_TRU");
        var them = json.readTree(bieuMauCu);
        ((tools.jackson.databind.node.ArrayNode) them.get("components")).addObject()
                .put("type", "textfield").put("key", "truongMoi");
        int moi = luuNhap("TAM_TRU", them.toString());

        kichHoat("TAM_TRU", moi).andExpect(status().isNoContent());
        assertThat(trangThai("TAM_TRU", moi)).isEqualTo("ACTIVE");
        assertThat(trangThai("TAM_TRU", cu)).isEqualTo("ARCHIVED");
        assertThat(phienBan("TAM_TRU")).isEqualTo(moi);
        assertThat(bieuMau("TAM_TRU")).contains("truongMoi");

        kichHoat("TAM_TRU", cu).andExpect(status().isNoContent());
        assertThat(trangThai("TAM_TRU", moi)).isEqualTo("ARCHIVED");
        assertThat(bieuMau("TAM_TRU")).isEqualTo(bieuMauCu);

        var truoc = jdbc.queryForList("SELECT NGAY_SUA FROM THU_TUC WHERE MA_THU_TUC = 'TAM_TRU'");
        kichHoat("TAM_TRU", cu).andExpect(status().isNoContent());
        kichHoat("TAM_TRU", cu).andExpect(status().isNoContent());
        assertThat(jdbc.queryForList("SELECT NGAY_SUA FROM THU_TUC WHERE MA_THU_TUC = 'TAM_TRU'")).isEqualTo(truoc);
    }

    @Test
    void UT_207_activate_missingMappedFields_returns400() throws Exception {
        int cu = phienBan("TAM_TRU");
        String goc = bieuMau("TAM_TRU");
        String doiKhoa = goc.replace("\"key\": \"hoTen\"", "\"key\": \"hoVaTen\"");
        assertThat(doiKhoa).isNotEqualTo(goc);
        kichHoat("TAM_TRU", luuNhap("TAM_TRU", doiKhoa)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("Họ, chữ đệm và tên (hoTen)")));
        kichHoat("TAM_TRU", luuNhap("TAM_TRU", chiGom("a"))).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("(soDinhDanh)")))
                .andExpect(jsonPath("$.message").value(containsString("(sdtLienHe)")));
        assertThat(phienBan("TAM_TRU")).isEqualTo(cu);
        assertThat(bieuMau("TAM_TRU")).isEqualTo(goc);
    }

    @Test
    void UT_208_activate_unknown_returns404() throws Exception {
        kichHoat("KHONG_CO", 1).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Không tìm thấy thủ tục."));
        for (String so : new String[] {"999", "abc"}) {
            kichHoat("TAM_TRU", so).andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.message").value("Không tìm thấy phiên bản biểu mẫu."));
        }
    }

    @Test
    void UT_209_concurrentActivations_leaveOneActive() throws Exception {
        jdbc.update("UPDATE THU_TUC SET ANH_XA_DIEN_SAN = NULL WHERE MA_THU_TUC = 'GPLX'");
        int a = luuNhap("GPLX", chiGom("a"));
        int b = luuNhap("GPLX", chiGom("b"));
        try (var chay = Executors.newFixedThreadPool(2)) {
            var viec = IntStream.of(a, b).<Callable<Object>>mapToObj(so -> () -> {
                kichHoat("GPLX", so).andExpect(status().isNoContent());
                return null;
            }).toList();
            for (var ketQua : chay.invokeAll(viec)) ketQua.get();
        }
        assertThat(jdbc.queryForObject("""
                SELECT count(*) FROM BIEU_MAU_THU_TUC b JOIN THU_TUC t ON t.ID = b.ID_THU_TUC
                 WHERE t.MA_THU_TUC = 'GPLX' AND b.TRANG_THAI = 'ACTIVE' AND b.PHIEN_BAN = t.PHIEN_BAN
                   AND b.BIEU_MAU_JSON = t.BIEU_MAU_JSON""", Integer.class)).isEqualTo(1);
    }

    @Test
    void UT_210_activate_dbFailure_rollsBack() throws Exception {
        int cu = phienBan("TAM_TRU");
        int moi = luuNhap("TAM_TRU", bieuMau("TAM_TRU"));
        doThrow(new DataAccessResourceFailureException("x")).when(namedJdbc).update(contains("UPDATE THU_TUC t"), anyMap());
        kichHoat("TAM_TRU", moi).andExpect(status().isInternalServerError());
        assertThat(trangThai("TAM_TRU", cu)).isEqualTo("ACTIVE");
        assertThat(trangThai("TAM_TRU", moi)).isEqualTo("DRAFT");
    }

    @Test
    void UT_214_save_reportsAtMostTenReasons() throws Exception {
        String[] sai = IntStream.range(0, 12).mapToObj(i -> i + "x").toArray(String[]::new);
        int truoc = soDong();
        String than = luu("TAM_TRU", "{\"bieuMau\":" + chiGom(sai) + "}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MSG-E028")).andReturn().getResponse().getContentAsString();
        assertThat(json.readTree(than).get("message").asString().split("; ")).hasSize(10);
        assertThat(soDong()).isEqualTo(truoc);
    }

    @Test
    void UT_215_save_dbTimeout_returns503() throws Exception {
        int truoc = soDong();
        doThrow(new QueryTimeoutException("x")).when(namedJdbc)
                .queryForObject(contains("INSERT INTO BIEU_MAU_THU_TUC"), anyMap(), eq(Integer.class));
        luu("TAM_TRU", "{\"bieuMau\":" + chiGom("a") + "}").andExpect(status().isServiceUnavailable());
        assertThat(soDong()).isEqualTo(truoc);
    }

    @Test
    void UT_216_activate_withoutMapping_skipsFieldCheck() throws Exception {
        jdbc.update("UPDATE THU_TUC SET ANH_XA_DIEN_SAN = NULL WHERE MA_THU_TUC = 'TAM_VANG'");
        kichHoat("TAM_VANG", luuNhap("TAM_VANG", chiGom("a"))).andExpect(status().isNoContent());
    }
}
