/* Thống kê hồ sơ trên PostgreSQL thật (UT-261..UT-264). */
package vn.tthc.officer.thongke;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import vn.tthc.officer.taikhoan.NguoiDungRepository;
import vn.tthc.officer.xacthuc.JwtService;
import vn.tthc.officer.test.PostgresTestcontainer;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestcontainer.class)
@ActiveProfiles("test")
class ThongKeApiTest {

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired JwtService jwt;
    @Autowired NguoiDungRepository nguoiDungRepository;
    @MockitoSpyBean NamedParameterJdbcTemplate namedJdbc;

    private final List<UUID> hoSoDaThem = new ArrayList<>();

    @AfterEach
    void don() {
        hoSoDaThem.forEach(id -> jdbc.update("DELETE FROM HO_SO WHERE ID = ?", id));
        hoSoDaThem.clear();
        jdbc.update("UPDATE THU_TUC SET DANG_AP_DUNG = TRUE WHERE MA_THU_TUC = 'THUONG_TRU'"); // V25 đã bật lại
    }

    private void themHoSo(String maThuTuc, String trangThai) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO HO_SO (ID, ID_THU_TUC, PHIEN_BAN_BIEU_MAU, ID_NGUOI_NOP, TRANG_THAI, DU_LIEU_TO_KHAI, NGUOI_TAO, NGUOI_SUA)
                SELECT ?, t.ID, t.PHIEN_BAN, n.ID, ?, '{}'::jsonb, n.ID, n.ID
                  FROM THU_TUC t, NGUOI_DUNG n
                 WHERE t.MA_THU_TUC = ? AND n.VAI_TRO = 'CITIZEN' LIMIT 1""", id, trangThai, maThuTuc);
        hoSoDaThem.add(id);
    }

    private ResultActions goi(String tenDangNhap) throws Exception {
        var request = get("/api/thong-ke/ho-so");
        if (tenDangNhap != null) {
            request.header("Authorization", "Bearer "
                    + jwt.phatHanh(nguoiDungRepository.findByTenDangNhap(tenDangNhap).orElseThrow()).value());
        }
        return mvc.perform(request);
    }

    private static String dong(String maThuTuc) { return "$.danhSach[?(@.maThuTuc=='" + maThuTuc + "')]"; }

    private int dem(String trangThai) {
        return jdbc.queryForObject("""
                SELECT count(*) FROM HO_SO h JOIN THU_TUC t ON t.ID = h.ID_THU_TUC
                 WHERE t.MA_THU_TUC = 'TAM_TRU' AND h.TRANG_THAI = ?""", Integer.class, trangThai);
    }

    @Test
    void UT_261_dem_theo_thu_tuc_va_trang_thai() throws Exception {
        themHoSo("TAM_TRU", "DRAFT");
        themHoSo("TAM_TRU", "DRAFT");
        themHoSo("TAM_TRU", "SUBMITTED");
        int tong = jdbc.queryForObject("""
                SELECT count(*) FROM HO_SO h JOIN THU_TUC t ON t.ID = h.ID_THU_TUC WHERE t.MA_THU_TUC = 'TAM_TRU'""",
                Integer.class);

        goi("admin").andExpect(status().isOk())
                .andExpect(jsonPath(dong("TAM_TRU") + ".theoTrangThai.DRAFT").value(dem("DRAFT")))
                .andExpect(jsonPath(dong("TAM_TRU") + ".theoTrangThai.SUBMITTED").value(dem("SUBMITTED")))
                .andExpect(jsonPath(dong("TAM_TRU") + ".theoTrangThai.REJECTED").value(dem("REJECTED")))
                .andExpect(jsonPath(dong("TAM_TRU") + ".tongSo").value(tong))
                .andExpect(jsonPath("$..duLieuToKhai").isEmpty())
                .andExpect(jsonPath("$..id").isEmpty());
    }

    @Test
    void UT_262_thu_tuc_ngung_ap_dung_chi_hien_khi_co_ho_so() throws Exception {
        jdbc.update("UPDATE THU_TUC SET DANG_AP_DUNG = FALSE WHERE MA_THU_TUC = 'THUONG_TRU'");
        boolean coHoSo = jdbc.queryForObject("""
                SELECT count(*) > 0 FROM HO_SO h JOIN THU_TUC t ON t.ID = h.ID_THU_TUC
                 WHERE t.MA_THU_TUC = 'THUONG_TRU'""", Boolean.class);
        goi("admin").andExpect(jsonPath(dong("THUONG_TRU") + ".maThuTuc").value(coHoSo
                ? org.hamcrest.Matchers.hasSize(1) : org.hamcrest.Matchers.hasSize(0)));
        themHoSo("THUONG_TRU", "DRAFT");
        goi("admin").andExpect(jsonPath(dong("THUONG_TRU") + ".maThuTuc").value(org.hamcrest.Matchers.hasSize(1)));
    }

    @Test
    void UT_263_chi_admin_duoc_xem() throws Exception {
        goi(null).andExpect(status().isUnauthorized());
        goi("canbo1").andExpect(status().isForbidden());
    }

    @Test
    void UT_264_loi_csdl_khong_lo_noi_dung() throws Exception {
        doThrow(new QueryTimeoutException("bi mat")).when(namedJdbc).query(contains("SO_LUONG"), any(RowCallbackHandler.class));
        goi("admin").andExpect(status().isServiceUnavailable()).andExpect(jsonPath("$.message").value("Hệ thống đang bận, vui lòng thử lại sau."));
        doThrow(new DataAccessResourceFailureException("bi mat")).when(namedJdbc)
                .query(contains("SO_LUONG"), any(RowCallbackHandler.class));
        goi("admin").andExpect(status().isInternalServerError()).andExpect(jsonPath("$.message").value("Hệ thống đang bận, vui lòng thử lại sau."));
    }
}
