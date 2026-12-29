/* DD-API-CIT-001 – nhánh lỗi CSDL (UT-020..UT-022), giả lập NguoiDungRepository. */
package vn.tthc.citizen.xacthuc;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.SQLException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.CannotGetJdbcConnectionException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.CannotCreateTransactionException;
import tools.jackson.databind.ObjectMapper;
import vn.tthc.citizen.taikhoan.NguoiDung;
import vn.tthc.citizen.taikhoan.NguoiDungRepository;
import vn.tthc.citizen.test.PostgresTestcontainer;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestcontainer.class)
@ActiveProfiles("test")
class DangKyDbFailureTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @MockitoBean NguoiDungRepository users;

    ResultActions register() throws Exception {
        return mvc.perform(post("/api/xac-thuc/dang-ky").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(DangKyApiTest.d0())));
    }

    @Test
    void UT_020_uniqueViolationOnInsert_returns409() throws Exception {
        when(users.existsBySoCanCuocCongDanOrTenDangNhapOrEmailIgnoreCase(anyString(), anyString(), anyString()))
                .thenReturn(false);
        when(users.saveAndFlush(any(NguoiDung.class))).thenThrow(new DataIntegrityViolationException(
                "UX_NGUOI_DUNG_SO_CCCD", new SQLException("duplicate key", "23505")));
        register().andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("MSG-E005"));
    }

    @Test
    void UT_021_queryTimeout_returns503WithoutStacktrace() throws Exception {
        when(users.existsBySoCanCuocCongDanOrTenDangNhapOrEmailIgnoreCase(anyString(), anyString(), anyString()))
                .thenThrow(new QueryTimeoutException("timeout"));
        register()
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("MSG-E999"))
                .andExpect(jsonPath("$.message").value("Hệ thống đang bận, vui lòng thử lại sau."))
                .andExpect(content().string(not(containsString("Exception"))))
                .andExpect(header().exists("X-Trace-Id"));
    }

    @Test
    void UT_229_noDatabaseConnection_returns503() throws Exception {
        when(users.existsBySoCanCuocCongDanOrTenDangNhapOrEmailIgnoreCase(anyString(), anyString(), anyString()))
                .thenThrow(new CannotCreateTransactionException("pool"), new CannotGetJdbcConnectionException("pool"));
        for (int i = 0; i < 2; i++) {
            register().andExpect(status().isServiceUnavailable()).andExpect(jsonPath("$.code").value("MSG-E999"))
                    .andExpect(content().string(not(containsString("Exception"))));
        }
    }

    @Test
    void UT_022_otherDbError_returns500WithoutStacktrace() throws Exception {
        when(users.existsBySoCanCuocCongDanOrTenDangNhapOrEmailIgnoreCase(anyString(), anyString(), anyString()))
                .thenReturn(false);
        when(users.saveAndFlush(any(NguoiDung.class))).thenThrow(new DataAccessResourceFailureException("db down"));
        register()
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("MSG-E999"))
                .andExpect(content().string(not(containsString("Exception"))));
    }
}
