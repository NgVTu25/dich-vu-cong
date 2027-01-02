/** Kiểm thử tích hợp API-OFF-023 (F-OFF-017): đơn vị và địa bàn phụ trách. */
package vn.tthc.officer.donvi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.ObjectMapper;
import vn.tthc.officer.taikhoan.NguoiDungRepository;
import vn.tthc.officer.test.PostgresTestcontainer;
import vn.tthc.officer.xacthuc.JwtService;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestcontainer.class)
@ActiveProfiles("test")
class DonViApiTest {

    static final String GOC = "/api/don-vi";

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;
    @Autowired JwtService jwt;
    @Autowired NguoiDungRepository nguoiDungRepository;
    @MockitoSpyBean NamedParameterJdbcTemplate jdbcCoTen;
    @MockitoBean Clock dongHo;

    @BeforeEach
    void chuanBi() {
        donDep();
        when(dongHo.instant()).thenReturn(Instant.parse("2027-01-02T05:00:00Z"));
    }

    @AfterEach
    void donDep() {
        jdbc.update("DELETE FROM NHAT_KY_THAO_TAC");
        jdbc.update("DELETE FROM DIA_BAN_DON_VI");
        jdbc.update("DELETE FROM CAN_BO_LINH_VUC");
        jdbc.update("DELETE FROM DON_VI");
    }

    String token(String tenDangNhap) {
        return "Bearer " + jwt.phatHanh(nguoiDungRepository.findByTenDangNhap(tenDangNhap).orElseThrow()).value();
    }

    ResultActions gui(boolean taoMoi, String duongDan, Object than, String token) throws Exception {
        var yeuCau = (taoMoi ? post(duongDan) : put(duongDan))
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(than));
        return mvc.perform(token == null ? yeuCau : yeuCau.header("Authorization", token));
    }

    ResultActions xem(String duongDan) throws Exception {
        return mvc.perform(get(duongDan).header("Authorization", token("admin")));
    }

    static Map<String, Object> donVi(String ma, String loai, Integer maXa) {
        Map<String, Object> than = new HashMap<>();
        than.put("maDonVi", ma);
        than.put("tenDonVi", "Đơn vị " + ma);
        than.put("loaiDonVi", loai);
        than.put("maTinh", 1);
        than.put("maXa", maXa);
        than.put("dangHoatDong", true);
        return than;
    }

    String tao(String ma, String loai, Integer maXa) throws Exception {
        String than = gui(true, GOC, donVi(ma, loai, maXa), token("admin"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return json.readTree(than).get("id").asString();
    }

    static Map<String, Object> dong(String maThuTuc, Integer maXa) {
        Map<String, Object> dong = new HashMap<>();
        dong.put("maThuTuc", maThuTuc);
        dong.put("maTinh", 1);
        dong.put("maXa", maXa);
        return dong;
    }

    ResultActions luuDiaBan(String id, List<Map<String, Object>> diaBan) throws Exception {
        return gui(false, GOC + "/" + id + "/dia-ban", Map.of("diaBan", diaBan), token("admin"));
    }

    List<String> diaBanTrongCsdl() {
        return jdbc.queryForList("SELECT MA_THU_TUC || ':' || NGAY_HIEU_LUC || ':' || coalesce(NGAY_HET_HIEU_LUC::text, '-') "
                + "FROM DIA_BAN_DON_VI ORDER BY 1", String.class);
    }

    long demNhatKy(String thaoTac) {
        return jdbc.queryForObject("SELECT count(*) FROM NHAT_KY_THAO_TAC WHERE THAO_TAC = ? AND LOAI_DOI_TUONG = 'UNIT'",
                Long.class, thaoTac);
    }

    @Test
    void UT_311_taoMoiLoaiDocLaiDungTimKiemVaPhanTrang() throws Exception {
        tao("CAX-01", "CONG_AN_XA", 4);
        tao("CSGT-01", "PHONG_CSGT", null);

        xem(GOC).andExpect(status().isOk())
                .andExpect(jsonPath("$.tongSo").value(2))
                .andExpect(jsonPath("$.danhSach[0].maDonVi").value("CAX-01"))
                .andExpect(jsonPath("$.danhSach[0].maXa").value(4))
                .andExpect(jsonPath("$.danhSach[0].dangHoatDong").value(true))
                .andExpect(jsonPath("$.danhSach[0].diaBan").isEmpty())
                .andExpect(jsonPath("$.danhSach[1].loaiDonVi").value("PHONG_CSGT"));
        xem(GOC + "?tuKhoa=csgt").andExpect(jsonPath("$.tongSo").value(1));
        xem(GOC + "?tuKhoa=đơn vị CAX").andExpect(jsonPath("$.tongSo").value(1));
        xem(GOC + "?tuKhoa=%").andExpect(jsonPath("$.tongSo").value(0));
        xem(GOC + "?kichThuoc=1&trang=1").andExpect(jsonPath("$.danhSach[0].maDonVi").value("CSGT-01"))
                .andExpect(jsonPath("$.tongSoTrang").value(2));
        xem(GOC + "?kichThuoc=101").andExpect(status().isBadRequest()).andExpect(jsonPath("$.fields.kichThuoc").exists());
        xem(GOC + "?tuKhoa=" + "a".repeat(101)).andExpect(status().isBadRequest());
        assertThat(demNhatKy("UNIT_CREATE")).isEqualTo(2);
    }

    @Test
    void UT_311_suaNgungVaMoLaiKhongDoiLoaiVaMa() throws Exception {
        String id = tao("CAX-01", "CONG_AN_XA", 4);
        Map<String, Object> sua = donVi("KHAC", "PHONG_CSGT", 5);
        sua.put("tenDonVi", "  Tên mới  ");
        sua.put("dangHoatDong", false);

        gui(false, GOC + "/" + id, sua, token("admin")).andExpect(status().isNoContent());
        xem(GOC).andExpect(jsonPath("$.danhSach[0].tenDonVi").value("Tên mới"))
                .andExpect(jsonPath("$.danhSach[0].maDonVi").value("CAX-01"))
                .andExpect(jsonPath("$.danhSach[0].loaiDonVi").value("CONG_AN_XA"))
                .andExpect(jsonPath("$.danhSach[0].maXa").value(5))
                .andExpect(jsonPath("$.danhSach[0].dangHoatDong").value(false));
        sua.put("dangHoatDong", true);
        gui(false, GOC + "/" + id, sua, token("admin")).andExpect(status().isNoContent());
        xem(GOC).andExpect(jsonPath("$.danhSach[0].dangHoatDong").value(true));
        assertThat(demNhatKy("UNIT_UPDATE")).isEqualTo(2);
    }

    @Test
    void UT_312_trungMaTraVe409() throws Exception {
        tao("CAX-01", "CONG_AN_XA", 4);
        gui(true, GOC, donVi("CAX-01", "CONG_AN_XA", 5), token("admin"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("MSG-E040"));
    }

    @ParameterizedTest
    @CsvSource({
            "cax-01, CONG_AN_XA, 4,  maDonVi",
            "A,      CONG_AN_XA, 4,  maDonVi",
            "CAX-01, XA,         4,  loaiDonVi",
            "CAX-01, CONG_AN_XA, ,   maXa",
            "CAX-01, CONG_AN_XA, 0,  maXa",
            "CSGT,   PHONG_CSGT, 4,  maXa",
    })
    void duLieuDonViSaiTraVe400TheoO(String ma, String loai, Integer maXa, String o) throws Exception {
        gui(true, GOC, donVi(ma, loai, maXa), token("admin"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fields." + o).exists());
    }

    @Test
    void thieuTenTinhVaTrangThaiTraVe400() throws Exception {
        gui(true, GOC, Map.of("tenDonVi", "x".repeat(256)), token("admin"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.maDonVi").exists())
                .andExpect(jsonPath("$.fields.tenDonVi").exists())
                .andExpect(jsonPath("$.fields.loaiDonVi").exists())
                .andExpect(jsonPath("$.fields.maTinh").exists());
        String id = tao("CAX-01", "CONG_AN_XA", 4);
        gui(false, GOC + "/" + id, Map.of("tenDonVi", "A", "maTinh", 1, "maXa", 4), token("admin"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fields.dangHoatDong").exists());
    }

    @Test
    void UT_313_thayDiaBanChiDongPhanBiBo() throws Exception {
        String id = tao("CAX-01", "CONG_AN_XA", 4);
        luuDiaBan(id, List.of(dong("TAM_TRU", 4), dong("TAM_VANG", 4))).andExpect(status().isNoContent());

        when(dongHo.instant()).thenReturn(Instant.parse("2027-01-05T05:00:00Z"));
        luuDiaBan(id, List.of(dong("TAM_TRU", 4), dong("THUONG_TRU", 4))).andExpect(status().isNoContent());

        assertThat(diaBanTrongCsdl()).containsExactly(
                "TAM_TRU:2027-01-02:-", "TAM_VANG:2027-01-02:2027-01-04", "THUONG_TRU:2027-01-05:-");
        xem(GOC).andExpect(jsonPath("$.danhSach[0].diaBan.length()").value(2));

        luuDiaBan(id, List.of()).andExpect(status().isNoContent());
        xem(GOC).andExpect(jsonPath("$.danhSach[0].diaBan").isEmpty());
        assertThat(demNhatKy("UNIT_AREA_UPDATE")).isEqualTo(3);
    }

    @Test
    void luuHaiLanTrongNgayKhongSinhNgayKetThucTruocNgayBatDau() throws Exception {
        String id = tao("CAX-01", "CONG_AN_XA", 4);
        luuDiaBan(id, List.of(dong("TAM_TRU", 4))).andExpect(status().isNoContent());
        luuDiaBan(id, List.of(dong("TAM_VANG", 4))).andExpect(status().isNoContent());

        assertThat(diaBanTrongCsdl()).containsExactly("TAM_VANG:2027-01-02:-");
    }

    @Test
    void ngayHieuLucTinhTheoGioVietNam() throws Exception {
        // 06:30 ngày 03/01 giờ Việt Nam, UTC vẫn là ngày 02/01.
        when(dongHo.instant()).thenReturn(Instant.parse("2027-01-02T23:30:00Z"));
        String id = tao("CAX-01", "CONG_AN_XA", 4);
        luuDiaBan(id, List.of(dong("TAM_TRU", 4))).andExpect(status().isNoContent());

        assertThat(jdbc.queryForObject("SELECT NGAY_HIEU_LUC FROM DIA_BAN_DON_VI", LocalDate.class))
                .isEqualTo(LocalDate.of(2027, 1, 3));
    }

    @Test
    void UT_314_diaBanCuaDonViKhacTraVe409KhongDoiGi() throws Exception {
        String a = tao("CAX-01", "CONG_AN_XA", 4);
        String b = tao("CAX-02", "CONG_AN_XA", 5);
        luuDiaBan(a, List.of(dong("TAM_TRU", 4))).andExpect(status().isNoContent());
        luuDiaBan(b, List.of(dong("TAM_VANG", 5))).andExpect(status().isNoContent());
        List<String> truoc = diaBanTrongCsdl();

        when(dongHo.instant()).thenReturn(Instant.parse("2027-01-05T05:00:00Z"));
        luuDiaBan(b, List.of(dong("TAM_TRU", 4)))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("MSG-E040"));

        assertThat(diaBanTrongCsdl()).isEqualTo(truoc);
        assertThat(demNhatKy("UNIT_AREA_UPDATE")).isEqualTo(2);
    }

    @Test
    void haiQuanTriCungGianhMotDiaBanChiMotNguoiThanhCong() throws Exception {
        String a = tao("CAX-01", "CONG_AN_XA", 4);
        String b = tao("CAX-02", "CONG_AN_XA", 5);
        String token = token("admin");
        var ketQua = new ArrayList<CompletableFuture<Integer>>();
        for (String id : List.of(a, b)) {
            ketQua.add(CompletableFuture.supplyAsync(() -> {
                try {
                    return gui(false, GOC + "/" + id + "/dia-ban", Map.of("diaBan", List.of(dong("TAM_TRU", 4))), token)
                            .andReturn().getResponse().getStatus();
                } catch (Exception e) {
                    throw new IllegalStateException(e);
                }
            }));
        }

        assertThat(ketQua.stream().map(CompletableFuture::join).toList()).containsExactlyInAnyOrder(204, 409);
        assertThat(diaBanTrongCsdl()).hasSize(1);
    }

    @Test
    void haiDonViHoanDoiDiaBanCungLucKhongTraVe500() throws Exception {
        String a = tao("CAX-01", "CONG_AN_XA", 4);
        String b = tao("CAX-02", "CONG_AN_XA", 5);
        String token = token("admin");
        for (int lan = 0; lan < 20; lan++) {
            jdbc.update("DELETE FROM DIA_BAN_DON_VI");
            luuDiaBan(a, List.of(dong("TAM_TRU", 4))).andExpect(status().isNoContent());
            luuDiaBan(b, List.of(dong("TAM_VANG", 4))).andExpect(status().isNoContent());

            var ketQua = List.of(Map.entry(a, "TAM_VANG"), Map.entry(b, "TAM_TRU")).stream()
                    .map(yeuCau -> CompletableFuture.supplyAsync(() -> {
                        try {
                            return gui(false, GOC + "/" + yeuCau.getKey() + "/dia-ban",
                                    Map.of("diaBan", List.of(dong(yeuCau.getValue(), 4))), token)
                                    .andReturn().getResponse().getStatus();
                        } catch (Exception e) {
                            throw new IllegalStateException(e);
                        }
                    }))
                    .toList();

            assertThat(ketQua.stream().map(CompletableFuture::join).toList()).isSubsetOf(204, 409);
        }
    }

    @Test
    void ngungDonViVanGiuDiaBanVaPhanCong() throws Exception {
        String id = tao("CAX-01", "CONG_AN_XA", 4);
        luuDiaBan(id, List.of(dong("TAM_TRU", 4))).andExpect(status().isNoContent());
        jdbc.update("INSERT INTO CAN_BO_LINH_VUC (ID_CAN_BO, ID_DON_VI, LINH_VUC, NGUOI_TAO, NGUOI_SUA) "
                + "SELECT ID, ?::uuid, 'Đăng ký, quản lý cư trú', ID, ID FROM NGUOI_DUNG WHERE TEN_DANG_NHAP = 'canbo1'", id);
        Map<String, Object> sua = donVi("CAX-01", "CONG_AN_XA", 4);
        sua.put("dangHoatDong", false);

        gui(false, GOC + "/" + id, sua, token("admin")).andExpect(status().isNoContent());

        assertThat(diaBanTrongCsdl()).containsExactly("TAM_TRU:2027-01-02:-");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM CAN_BO_LINH_VUC", Long.class)).isEqualTo(1);
    }

    @ParameterizedTest
    @CsvSource({
            "CONG_AN_XA, GPLX,    4, diaBan[0].maThuTuc",
            "CONG_AN_XA, LA,      4, diaBan[0].maThuTuc",
            "CONG_AN_XA, TAM_TRU,  , diaBan[0].maXa",
            "PHONG_CSGT, TAM_TRU,  , diaBan[0].maThuTuc",
            "PHONG_CSGT, GPLX,    4, diaBan[0].maXa",
    })
    void diaBanSaiLoaiDonViTraVe400(String loai, String maThuTuc, Integer maXa, String o) throws Exception {
        String id = tao("DV-01", loai, loai.equals("CONG_AN_XA") ? 4 : null);
        luuDiaBan(id, List.of(dong(maThuTuc, maXa)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fields['" + o + "']").exists());
        assertThat(diaBanTrongCsdl()).isEmpty();
    }

    @Test
    void diaBanTrungDongThieuHoacQuaNhieuTraVe400() throws Exception {
        String id = tao("CSGT-01", "PHONG_CSGT", null);
        luuDiaBan(id, List.of(dong("GPLX", null), dong("GPLX", null)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fields['diaBan[1].maThuTuc']").exists());
        gui(false, GOC + "/" + id + "/dia-ban", Map.of(), token("admin"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fields.diaBan").exists());
        luuDiaBan(id, java.util.Collections.nCopies(1001, dong("GPLX", null)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fields.diaBan").exists());
    }

    @Test
    void donViKhongTonTaiTraVe404() throws Exception {
        for (String id : List.of("00000000-0000-0000-0000-000000000000", "abc")) {
            gui(false, GOC + "/" + id, donVi("X1", "CONG_AN_XA", 4), token("admin"))
                    .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("MSG-E010"));
            luuDiaBan(id, List.of()).andExpect(status().isNotFound());
        }
    }

    @ParameterizedTest
    @CsvSource({"canbo1, 403", "001090000001, 403", ", 401"})
    void UT_317_khongPhaiQuanTriBiChan(String tenDangNhap, int maTrangThai) throws Exception {
        String token = tenDangNhap == null ? null : token(tenDangNhap);
        String id = "00000000-0000-0000-0000-000000000000";
        var xem = get(GOC);
        mvc.perform(token == null ? xem : xem.header("Authorization", token)).andExpect(status().is(maTrangThai));
        gui(true, GOC, donVi("X1", "CONG_AN_XA", 4), token).andExpect(status().is(maTrangThai));
        gui(false, GOC + "/" + id, donVi("X1", "CONG_AN_XA", 4), token).andExpect(status().is(maTrangThai));
        gui(false, GOC + "/" + id + "/dia-ban", Map.of("diaBan", List.of()), token).andExpect(status().is(maTrangThai));
    }

    @Test
    void ghiNhatKyLoiThiHuyCaThaoTac() throws Exception {
        doThrow(new DataAccessResourceFailureException("mất kết nối")).when(jdbcCoTen)
                .batchUpdate(argThat((String sql) -> sql != null && sql.contains("NHAT_KY_THAO_TAC")),
                        org.mockito.ArgumentMatchers.any(SqlParameterSource[].class));

        gui(true, GOC, donVi("CAX-01", "CONG_AN_XA", 4), token("admin")).andExpect(status().is5xxServerError());

        assertThat(jdbc.queryForObject("SELECT count(*) FROM DON_VI", Long.class)).isZero();
    }

    @Test
    void traCuuNhatKyHienTenDonVi() throws Exception {
        tao("CAX-01", "CONG_AN_XA", 4);

        xem("/api/nhat-ky?thaoTac=UNIT_CREATE").andExpect(status().isOk())
                .andExpect(jsonPath("$.danhSach[0].tenDoiTuong").value("Đơn vị CAX-01"));
    }
}
