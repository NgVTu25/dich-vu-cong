/** Kiểm thử tích hợp API-OFF-024 (F-OFF-017): phân công cán bộ vào đơn vị, lĩnh vực. */
package vn.tthc.officer.donvi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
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
import org.springframework.test.context.ActiveProfiles;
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
class PhanCongApiTest {

    static final String GOC = "/api/tai-khoan-can-bo";
    static final String CU_TRU = "Đăng ký, quản lý cư trú";

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;
    @Autowired JwtService jwt;
    @Autowired NguoiDungRepository nguoiDungRepository;
    @MockitoSpyBean NamedParameterJdbcTemplate jdbcCoTen;

    UUID canBo;
    UUID donViA;
    UUID donViB;

    @BeforeEach
    void chuanBi() {
        donDep();
        canBo = idCua("canbo1");
        donViA = themDonVi("CAX-A", true);
        donViB = themDonVi("CAX-B", true);
    }

    @AfterEach
    void donDep() {
        jdbc.update("DELETE FROM NHAT_KY_THAO_TAC");
        jdbc.update("DELETE FROM CAN_BO_LINH_VUC");
        jdbc.update("DELETE FROM DON_VI");
        jdbc.update("UPDATE NGUOI_DUNG SET TRANG_THAI = 'ACTIVE' WHERE TEN_DANG_NHAP = 'canbo1'");
    }

    UUID themDonVi(String ma, boolean dangHoatDong) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO DON_VI (ID, MA_DON_VI, TEN_DON_VI, LOAI_DON_VI, MA_TINH, MA_XA, DANG_HOAT_DONG, NGUOI_TAO, NGUOI_SUA)
                VALUES (?, ?, ?, 'CONG_AN_XA', 1, 4, ?, ?, ?)""", id, ma, "Đơn vị " + ma, dangHoatDong, id, id);
        return id;
    }

    UUID idCua(String tenDangNhap) {
        return nguoiDungRepository.findByTenDangNhap(tenDangNhap).orElseThrow().getMaNguoiDung();
    }

    String token(String tenDangNhap) {
        return "Bearer " + jwt.phatHanh(nguoiDungRepository.findByTenDangNhap(tenDangNhap).orElseThrow()).value();
    }

    static Map<String, Object> than(Object idDonVi, List<String> linhVuc) {
        Map<String, Object> than = new HashMap<>();
        than.put("idDonVi", idDonVi);
        than.put("linhVuc", linhVuc);
        return than;
    }

    ResultActions phanCong(Object id, Map<String, Object> than, String token) throws Exception {
        var yeuCau = put(GOC + "/" + id + "/phan-cong")
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(than));
        return mvc.perform(token == null ? yeuCau : yeuCau.header("Authorization", token));
    }

    ResultActions phanCong(Object id, Map<String, Object> than) throws Exception {
        return phanCong(id, than, token("admin"));
    }

    List<String> phanCongTrongCsdl() {
        return jdbc.queryForList("""
                SELECT n.TEN_DANG_NHAP || ':' || d.MA_DON_VI FROM CAN_BO_LINH_VUC c
                  JOIN NGUOI_DUNG n ON n.ID = c.ID_CAN_BO JOIN DON_VI d ON d.ID = c.ID_DON_VI ORDER BY 1""", String.class);
    }

    ResultActions danhSach() throws Exception {
        return mvc.perform(get(GOC + "?kichThuoc=100").header("Authorization", token("admin")));
    }

    static String cuaCanBo1(String truong) {
        return "$.danhSach[?(@.tenDangNhap=='canbo1')]." + truong;
    }

    @Test
    void UT_315_ganHienTrongDanhSachDoiDonViVaGo() throws Exception {
        danhSach().andExpect(jsonPath(cuaCanBo1("idDonVi")).value((Object) null))
                .andExpect(jsonPath(cuaCanBo1("linhVuc.length()")).value(0));

        phanCong(canBo, than(donViA, List.of(CU_TRU, CU_TRU))).andExpect(status().isNoContent());
        assertThat(phanCongTrongCsdl()).containsExactly("canbo1:CAX-A");
        danhSach().andExpect(jsonPath(cuaCanBo1("idDonVi")).value(donViA.toString()))
                .andExpect(jsonPath(cuaCanBo1("tenDonVi")).value("Đơn vị CAX-A"))
                .andExpect(jsonPath(cuaCanBo1("linhVuc[0]")).value(CU_TRU));

        phanCong(canBo, than(donViB, List.of(CU_TRU))).andExpect(status().isNoContent());
        assertThat(phanCongTrongCsdl()).containsExactly("canbo1:CAX-B");

        phanCong(canBo, than(null, List.of())).andExpect(status().isNoContent());
        assertThat(phanCongTrongCsdl()).isEmpty();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM NHAT_KY_THAO_TAC WHERE THAO_TAC = 'OFFICER_ASSIGN' "
                + "AND ID_DOI_TUONG = ?", Long.class, canBo)).isEqualTo(3);
    }

    @Test
    void canBoDaKhoaVanGanVaGoDuoc() throws Exception {
        jdbc.update("UPDATE NGUOI_DUNG SET TRANG_THAI = 'LOCKED' WHERE ID = ?", canBo);
        phanCong(canBo, than(donViA, List.of(CU_TRU))).andExpect(status().isNoContent());
        phanCong(canBo, than(null, List.of())).andExpect(status().isNoContent());
    }

    @ParameterizedTest
    @ValueSource(strings = {"admin", "001090000001", "00000000-0000-0000-0000-000000000000", "abc"})
    void UT_316_khongPhaiCanBoTraVe404(String dich) throws Exception {
        Object id = dich.equals("admin") || dich.startsWith("0010") ? idCua(dich) : dich;
        phanCong(id, than(donViA, List.of(CU_TRU)))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("MSG-E010"));
        assertThat(phanCongTrongCsdl()).isEmpty();
    }

    @Test
    void donViLaHoacDaNgungTraVe404VaGiuPhanCongCu() throws Exception {
        phanCong(canBo, than(donViA, List.of(CU_TRU))).andExpect(status().isNoContent());
        for (Object id : List.of(themDonVi("CAX-C", false), UUID.randomUUID(), "abc")) {
            phanCong(canBo, than(id, List.of(CU_TRU)))
                    .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("MSG-E010"));
        }
        assertThat(phanCongTrongCsdl()).containsExactly("canbo1:CAX-A");
    }

    @ParameterizedTest
    @CsvSource({"Đường bộ - Sát hạch, linhVuc", "La, linhVuc"})
    void linhVucKhongThuocLoaiDonViTraVe400(String linhVuc, String o) throws Exception {
        phanCong(canBo, than(donViA, List.of(linhVuc)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fields." + o).exists());
        assertThat(phanCongTrongCsdl()).isEmpty();
    }

    @Test
    void thieuDonViHoacLinhVucTraVe400() throws Exception {
        phanCong(canBo, than(null, List.of(CU_TRU)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fields.idDonVi").exists());
        phanCong(canBo, than(donViA, null))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fields.linhVuc").exists());
    }

    @ParameterizedTest
    @CsvSource({"canbo1, 403", "001090000001, 403", ", 401"})
    void UT_317_khongPhaiQuanTriBiChan(String tenDangNhap, int maTrangThai) throws Exception {
        String token = tenDangNhap == null ? null : token(tenDangNhap);
        phanCong(canBo, than(donViA, List.of(CU_TRU)), token).andExpect(status().is(maTrangThai));
    }

    @Test
    void ghiNhatKyLoiThiHuyPhanCong() throws Exception {
        doThrow(new DataAccessResourceFailureException("mất kết nối")).when(jdbcCoTen)
                .batchUpdate(argThat((String sql) -> sql != null && sql.contains("NHAT_KY_THAO_TAC")),
                        any(SqlParameterSource[].class));

        phanCong(canBo, than(donViA, List.of(CU_TRU))).andExpect(status().is5xxServerError());

        assertThat(phanCongTrongCsdl()).isEmpty();
    }
}
