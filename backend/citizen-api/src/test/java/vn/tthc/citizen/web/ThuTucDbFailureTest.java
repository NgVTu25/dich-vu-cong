/* DD-API-CIT-014, DD-API-CIT-015 – nhánh lỗi CSDL (UT-162), giả lập ThuTucRepository. */
package vn.tthc.citizen.web;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import vn.tthc.citizen.repo.ThuTucRepository;
import vn.tthc.citizen.test.PostgresTestcontainer;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestcontainer.class)
@ActiveProfiles("test")
class ThuTucDbFailureTest {

    @Autowired MockMvc mvc;
    @MockitoBean ThuTucRepository thuTucRepository;

    @ParameterizedTest
    @ValueSource(strings = {"/api/procedures", "/api/procedures/TAM_TRU"})
    void UT_162_dbError_returnsE999WithoutDetails(String duongDan) throws Exception {
        kiemTra(duongDan, new QueryTimeoutException("loi-bi-mat"), 503);
        kiemTra(duongDan, new DataAccessResourceFailureException("loi-bi-mat"), 500);
    }

    private void kiemTra(String duongDan, DataAccessException loi, int maHttp) throws Exception {
        doThrow(loi).when(thuTucRepository).layDanhSachDangApDung();
        doThrow(loi).when(thuTucRepository).findByMaThuTucAndDangApDungTrue(anyString());
        mvc.perform(get(duongDan))
                .andExpect(status().is(maHttp))
                .andExpect(jsonPath("$.code").value("MSG-E999"))
                .andExpect(content().string(not(containsString("loi-bi-mat"))));
    }
}
