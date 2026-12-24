/** Kiểm thử tích hợp API xử lý hồ sơ của cán bộ (UT-125..UT-128). */
package vn.tthc.officer.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import vn.tthc.officer.repo.NguoiDungRepository;
import vn.tthc.officer.security.JwtService;
import vn.tthc.officer.test.PostgresTestcontainer;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestcontainer.class)
@ActiveProfiles("test")
class HoSoXuLyApiTest {

    static final String TIEP_NHAN = "/api/ho-so/{id}/tiep-nhan";

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired JwtService jwt;
    @Autowired NguoiDungRepository nguoiDungRepository;

    @BeforeEach
    void chuanBi() {
        jdbc.update("DELETE FROM HO_SO");
    }

    UUID themHoSo(String trangThai) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO HO_SO (ID, MA_HO_SO, ID_THU_TUC, ID_NGUOI_NOP, TRANG_THAI, DU_LIEU_TO_KHAI, PHIEN_BAN_BIEU_MAU,
                                   NGUOI_TAO, NGUOI_SUA)
                SELECT ?, ?, t.ID, n.ID, ?, '{}', t.PHIEN_BAN, n.ID, n.ID
                  FROM THU_TUC t, NGUOI_DUNG n
                 WHERE t.MA_THU_TUC = 'TAM_TRU' AND n.SO_CCCD = '001090000001'
                """, id, "DRAFT".equals(trangThai) ? null : "HS-" + id.toString().substring(0, 8), trangThai);
        return id;
    }

    String bearer(String tenDangNhap) {
        return "Bearer " + jwt.phatHanh(nguoiDungRepository.findByTenDangNhap(tenDangNhap).orElseThrow()).value();
    }

    ResultActions tiepNhan(String tenDangNhap, Object id) throws Exception {
        return mvc.perform(post(TIEP_NHAN, id).header("Authorization", bearer(tenDangNhap)));
    }

    int demLichSu(UUID idHoSo) {
        return jdbc.queryForObject("SELECT count(*) FROM LICH_SU_HO_SO WHERE ID_HO_SO = ?", Integer.class, idHoSo);
    }

    @Test
    void UT_125_receive_assignsOfficerAndWritesHistory() throws Exception {
        UUID id = themHoSo("SUBMITTED");
        tiepNhan("canbo1", id).andExpect(status().isOk())
                .andExpect(jsonPath("$.trangThai").value("IN_REVIEW"))
                .andExpect(jsonPath("$.tenCanBoXuLy").value("Lê Văn Cường"))
                .andExpect(jsonPath("$.lichSu[*].thaoTac", contains("RECEIVE")))
                .andExpect(jsonPath("$.lichSu[0].trangThaiTruoc").value("SUBMITTED"))
                .andExpect(jsonPath("$.lichSu[0].trangThaiSau").value("IN_REVIEW"))
                .andExpect(jsonPath("$.lichSu[0].tenNguoiThucHien").value("Lê Văn Cường"))
                .andExpect(jsonPath("$.lichSu[0].ghiChu", nullValue()));
        assertThat(jdbc.queryForObject("SELECT NGUOI_SUA = ID_CAN_BO FROM HO_SO WHERE ID = ?", Boolean.class, id)).isTrue();
    }

    @Test
    void UT_126_receive_wrongStatus_returns409_andKeepsFirstOfficer() throws Exception {
        UUID daTiepNhan = themHoSo("SUBMITTED");
        tiepNhan("canbo1", daTiepNhan).andExpect(status().isOk());
        for (UUID id : new UUID[] {daTiepNhan, themHoSo("APPROVED")}) {
            tiepNhan("admin", id).andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("MSG-E011"))
                    .andExpect(jsonPath("$.message").value("Hồ sơ không ở trạng thái cho phép thao tác này."));
        }
        assertThat(demLichSu(daTiepNhan)).isEqualTo(1);
        assertThat(jdbc.queryForObject("""
                SELECT n.TEN_DANG_NHAP FROM HO_SO h JOIN NGUOI_DUNG n ON n.ID = h.ID_CAN_BO WHERE h.ID = ?""",
                String.class, daTiepNhan)).isEqualTo("canbo1");
    }

    @Test
    void UT_127_receive_unknownOrDraft_returns404() throws Exception {
        for (Object id : new Object[] {themHoSo("DRAFT"), UUID.randomUUID(), "abc"}) {
            tiepNhan("canbo1", id).andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("MSG-E010"))
                    .andExpect(jsonPath("$.message").value("Không tìm thấy hồ sơ."));
        }
    }

    @Test
    void UT_128_receive_requiresOfficerToken() throws Exception {
        UUID id = themHoSo("SUBMITTED");
        mvc.perform(post(TIEP_NHAN, id)).andExpect(status().isUnauthorized());
        tiepNhan("001090000001", id).andExpect(status().isForbidden());
        assertThat(demLichSu(id)).isZero();
    }
}
