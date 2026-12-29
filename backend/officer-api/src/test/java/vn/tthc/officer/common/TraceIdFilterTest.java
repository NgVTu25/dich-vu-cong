package vn.tthc.officer.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.ObjectMapper;
import vn.tthc.officer.test.PostgresTestcontainer;
import vn.tthc.officer.hoso.TraCuuHoSoService;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestcontainer.class)
@ActiveProfiles("test")
@ExtendWith(OutputCaptureExtension.class)
class TraceIdFilterTest {

    private static final String HEADER = "X-Trace-Id";

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @MockitoSpyBean TraCuuHoSoService traCuuHoSoService;

    private String dangNhap() throws Exception {
        String phanHoi = mvc.perform(post("/api/xac-thuc/dang-nhap").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tenDangNhap\":\"canbo1\",\"matKhau\":\"Canbo@123\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return json.readTree(phanHoi).get("token").asString();
    }

    private static List<String> dongRequest(CapturedOutput output, String maTraCuu) {
        return output.getAll().lines()
                .filter(l -> l.contains("http.request") && l.contains(maTraCuu)).toList();
    }

    @Test
    void UT_235_apiCall_logsOneLineWithoutQueryString(CapturedOutput output) throws Exception {
        String token = dangNhap();
        MvcResult ketQua = mvc.perform(get("/api/ho-so?tuKhoa=001090000001").header("Authorization", "Bearer " + token)
                .header(HEADER, "tra-cuu-0001")).andExpect(status().isOk()).andReturn();

        assertThat(ketQua.getResponse().getHeader(HEADER)).isEqualTo("tra-cuu-0001");
        assertThat(dongRequest(output, "tra-cuu-0001")).singleElement().asString()
                .contains("INFO", "http.request method=GET path=/api/ho-so status=200 tookMs=")
                .doesNotContain("tuKhoa", "maHoSo", "001090000001");
    }

    @Test
    void UT_236_healthCheck_isNotLogged(CapturedOutput output) throws Exception {
        mvc.perform(get("/actuator/health").header(HEADER, "tra-cuu-0002")).andExpect(status().isOk());
        assertThat(dongRequest(output, "tra-cuu-0002")).isEmpty();
    }

    @Test
    void UT_237_serverError_returnsTraceIdInBody(CapturedOutput output) throws Exception {
        String token = dangNhap();
        doThrow(new DataAccessResourceFailureException("loi-bi-mat")).when(traCuuHoSoService).layChiTiet(any());
        MvcResult loi500 = mvc.perform(get("/api/ho-so/00000000-0000-0000-0000-000000000001").header("Authorization", "Bearer " + token)
                .header(HEADER, "tra-cuu-0003")).andExpect(status().isInternalServerError()).andReturn();
        assertThat(json.readTree(loi500.getResponse().getContentAsString()).get("traceId").asString())
                .isEqualTo(loi500.getResponse().getHeader(HEADER)).isEqualTo("tra-cuu-0003");
        assertThat(output.getAll().lines().filter(l -> l.contains("ERROR") && l.contains("tra-cuu-0003"))).isNotEmpty();

        String loi400 = mvc.perform(post("/api/xac-thuc/dang-nhap").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest()).andReturn().getResponse().getContentAsString();
        assertThat(json.readTree(loi400).has("traceId")).isFalse();
    }

    @Test
    void UT_238_invalidHeader_getsNewTraceId() throws Exception {
        for (String gui : new String[] {null, "abc", "a".repeat(65), "co dau cach 123"}) {
            var request = get("/actuator/health");
            if (gui != null) request.header(HEADER, gui);
            String nhan = mvc.perform(request).andReturn().getResponse().getHeader(HEADER);
            assertThat(nhan).isNotEqualTo(gui);
            assertThat(UUID.fromString(nhan)).isNotNull();
        }
    }

    @Test
    void UT_240_exceptionEscapingFilter_logsStatus500(CapturedOutput output) {
        var request = new MockHttpServletRequest("GET", "/api/thu");
        request.addHeader(HEADER, "tra-cuu-0004");
        assertThatThrownBy(() -> new TraceIdFilter().doFilter(request, new MockHttpServletResponse(),
                (req, res) -> { throw new IllegalStateException("hỏng"); }))
                .isInstanceOf(IllegalStateException.class);
        assertThat(dongRequest(output, "tra-cuu-0004")).singleElement().asString().contains("status=500");
        assertThat(MDC.get("traceId")).isNull();
    }
}
