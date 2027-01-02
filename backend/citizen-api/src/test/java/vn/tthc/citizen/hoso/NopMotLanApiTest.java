/* Nộp hồ sơ gửi một lần: tờ khai và tệp trong một request (API-CIT-007, UT-273..279, UT-295); kho lưu trữ được giả lập. */
package vn.tthc.citizen.hoso;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.ObjectMapper;
import vn.tthc.citizen.common.LuuTruS3Exception;
import vn.tthc.citizen.taikhoan.NguoiDungRepository;
import vn.tthc.citizen.tep.LuuTruS3Service;
import vn.tthc.citizen.test.PostgresTestcontainer;
import vn.tthc.citizen.test.ToKhaiMau;
import vn.tthc.citizen.xacthuc.JwtService;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestcontainer.class)
@ActiveProfiles("test")
class NopMotLanApiTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;
    @Autowired JwtService jwtService;
    @Autowired NguoiDungRepository users;
    @MockitoBean LuuTruS3Service luuTru;

    String congDan1;
    String congDan2;

    @BeforeEach
    void layToken() {
        jdbc.update("DELETE FROM HO_SO WHERE TRANG_THAI = 'DRAFT'");
        congDan1 = bearer("001090000001");
        congDan2 = bearer("001090000002");
    }

    String bearer(String soCccd) {
        return "Bearer " + jwtService.phatHanh(users.findByTenDangNhap(soCccd).orElseThrow()).value();
    }

    static MockMultipartFile tep(String maGiayTo, String tenTep, byte[] noiDung) {
        return new MockMultipartFile(maGiayTo, tenTep, "application/octet-stream", noiDung);
    }

    static MockMultipartFile pdf(String maGiayTo) { return tep(maGiayTo, "tep.pdf", HoSoApiTest.PDF); }

    ResultActions nop(String token, UUID id, String maThuTuc, String toKhai, MockMultipartFile... cacTep) throws Exception {
        String hoSo = "{\"maThuTuc\":\"" + maThuTuc + "\",\"duLieuToKhai\":" + toKhai + "}";
        var yeuCau = multipart("/api/ho-so/{id}/nop", id);
        yeuCau.file(new MockMultipartFile("hoSo", "", MediaType.APPLICATION_JSON_VALUE, hoSo.getBytes("UTF-8")));
        Arrays.stream(cacTep).forEach(yeuCau::file);
        return mvc.perform(yeuCau.header("Authorization", token));
    }

    ResultActions nopTamTru(UUID id, MockMultipartFile... cacTep) throws Exception {
        return nop(congDan1, id, "TAM_TRU", ToKhaiMau.cua("TAM_TRU"), cacTep);
    }

    int dem(String bang, String cot, UUID id) {
        return jdbc.queryForObject("SELECT count(*) FROM " + bang + " WHERE " + cot + " = ?", Integer.class, id);
    }

    void khongCoGi(UUID id) {
        assertThat(dem("HO_SO", "ID", id)).isZero();
        verify(luuTru, never()).ghi(anyString(), any(), anyString());
    }

    @Test
    void UT_273_newDossierIsCreatedAndSubmittedInOneRequest() throws Exception {
        UUID id = UUID.randomUUID();

        nopTamTru(id, pdf("CT01"), pdf("CHO_O_HOP_PHAP"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id.toString()))
                .andExpect(jsonPath("$.trangThai").value("SUBMITTED"))
                .andExpect(jsonPath("$.maHoSo").isNotEmpty())
                .andExpect(jsonPath("$.hanGiaiQuyet").isNotEmpty())
                .andExpect(jsonPath("$.tepDinhKem.length()").value(2))
                .andExpect(jsonPath("$.lichSu.length()").value(1))
                .andExpect(jsonPath("$.lichSu[0].thaoTac").value("SUBMIT"));
        verify(luuTru, times(2)).ghi(anyString(), any(), anyString());
    }

    @Test
    void UT_274_savedGplxDraftIsSubmittedWithOldAndNewFiles() throws Exception {
        String body = "{\"maThuTuc\":\"GPLX\",\"duLieuToKhai\":" + ToKhaiMau.cua("GPLX") + "}";
        UUID id = UUID.fromString(json.readTree(mvc.perform(post("/api/ho-so").header("Authorization", congDan1)
                .contentType(MediaType.APPLICATION_JSON).content(body)).andReturn().getResponse().getContentAsString())
                .get("id").asString());
        mvc.perform(multipart("/api/ho-so/{id}/tep", id).file(tep("tep", "cu.pdf", HoSoApiTest.PDF))
                .param("maGiayTo", "HO_CHIEU").header("Authorization", congDan1)).andExpect(status().isCreated());

        nop(congDan1, id, "GPLX", ToKhaiMau.cua("GPLX"), pdf("GIAY_PHEP_LAI_XE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.trangThai").value("SUBMITTED"))
                .andExpect(jsonPath("$.tepDinhKem.length()").value(2))
                .andExpect(jsonPath("$.lichSu[1].trangThaiTruoc").value("DRAFT"));
    }

    @Test
    void UT_275_sendingTheSameIdAgainReturnsTheSameDossier() throws Exception {
        UUID id = UUID.randomUUID();
        nopTamTru(id, pdf("CT01")).andExpect(status().isOk());

        nopTamTru(id, pdf("CT01")).andExpect(status().isOk()).andExpect(jsonPath("$.tepDinhKem.length()").value(1));

        assertThat(dem("TEP_HO_SO", "ID_HO_SO", id)).isEqualTo(1);
        verify(luuTru, times(1)).ghi(anyString(), any(), anyString());
    }

    @Test
    void UT_276_idOfAnotherCitizenIsNotFound() throws Exception {
        UUID id = UUID.randomUUID();
        nopTamTru(id, pdf("CT01")).andExpect(status().isOk());

        nop(congDan2, id, "TAM_TRU", ToKhaiMau.cua("TAM_TRU"), pdf("CT01"))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("MSG-E010"));
    }

    @Test
    void UT_277_invalidRequestWritesNothing() throws Exception {
        UUID id = UUID.randomUUID();
        var ct01 = pdf("CT01");

        nopTamTru(id).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("MSG-E015"));
        nopTamTru(id, tep("CT01", "gia.pdf", "khong phai pdf".getBytes())).andExpect(jsonPath("$.code").value("MSG-E012"));
        nopTamTru(id, tep("CT01", "rong.pdf", new byte[0])).andExpect(jsonPath("$.code").value("MSG-E008"));
        nopTamTru(id, tep("CT01", "to.pdf", Arrays.copyOf(HoSoApiTest.PDF, 10 * 1024 * 1024 + 1)))
                .andExpect(jsonPath("$.code").value("MSG-E013"));
        nopTamTru(id, ct01, pdf("KHONG_CO")).andExpect(jsonPath("$.code").value("MSG-E014"));
        nopTamTru(id, ct01, ct01, ct01, ct01, ct01, ct01).andExpect(jsonPath("$.code").value("MSG-E026"));
        nop(congDan1, id, "TAM_TRU", "{}", ct01).andExpect(jsonPath("$.code").value("MSG-E006"));
        nop(congDan1, id, "KHONG_CO", "{}", ct01).andExpect(status().isNotFound());
        mvc.perform(multipart("/api/ho-so/{id}/nop", id).file(ct01).header("Authorization", congDan1))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("MSG-E006"));

        khongCoGi(id);
    }

    @Test
    void UT_278_totalSizeOverTheLimitIsRejected() throws Exception {
        UUID id = UUID.randomUUID();
        var chinMb = tep("CT01", "lon.pdf", Arrays.copyOf(HoSoApiTest.PDF, 9 * 1024 * 1024));
        var bayMb = tep("CT01", "vua.pdf", Arrays.copyOf(HoSoApiTest.PDF, 7 * 1024 * 1024));
        var quaMotByte = tep("CT01", "qua.pdf", Arrays.copyOf(HoSoApiTest.PDF, 7 * 1024 * 1024 + 1));

        nopTamTru(id, chinMb, chinMb, quaMotByte)
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("MSG-E052"));
        khongCoGi(id);

        nopTamTru(id, chinMb, chinMb, bayMb).andExpect(status().isOk());
    }

    @Test
    void UT_295_deletedDraftIsNotBroughtBack() throws Exception {
        String body = "{\"maThuTuc\":\"GPLX\",\"duLieuToKhai\":" + ToKhaiMau.cua("GPLX") + "}";
        UUID id = UUID.fromString(json.readTree(mvc.perform(post("/api/ho-so").header("Authorization", congDan1)
                .contentType(MediaType.APPLICATION_JSON).content(body)).andReturn().getResponse().getContentAsString())
                .get("id").asString());
        mvc.perform(delete("/api/ho-so/{id}", id).header("Authorization", congDan1)).andExpect(status().isNoContent());

        nop(congDan1, id, "GPLX", ToKhaiMau.cua("GPLX")).andExpect(status().isNotFound());

        khongCoGi(id);
    }

    @Test
    void UT_275_concurrentRequestsWithOneIdSubmitOnce() throws Exception {
        UUID id = UUID.randomUUID();
        // Cả hai cùng qua bước kiểm tra rồi mới ghi tệp, nên phải tranh nhau ở transaction cuối.
        CyclicBarrier cungGhi = new CyclicBarrier(2);
        doAnswer(goi -> cungGhi.await(10, TimeUnit.SECONDS)).when(luuTru).ghi(anyString(), any(), anyString());
        try (var luong = Executors.newFixedThreadPool(2)) {
            Callable<Integer> gui = () -> nopTamTru(id, pdf("CT01")).andReturn().getResponse().getStatus();

            for (var ketQua : luong.invokeAll(List.of(gui, gui))) assertThat(ketQua.get()).isEqualTo(200);
        }

        assertThat(dem("TEP_HO_SO", "ID_HO_SO", id)).isEqualTo(1);
        assertThat(dem("LICH_SU_HO_SO", "ID_HO_SO", id)).isEqualTo(1);
        verify(luuTru, times(1)).xoa(anyString());
    }

    @Test
    void UT_279_storageFailureRemovesFilesAlreadyWritten() throws Exception {
        UUID id = UUID.randomUUID();
        doNothing().doThrow(new LuuTruS3Exception("kho loi", null)).when(luuTru).ghi(anyString(), any(), anyString());

        nopTamTru(id, pdf("CT01"), pdf("CHO_O_HOP_PHAP")).andExpect(status().isServiceUnavailable());

        assertThat(dem("HO_SO", "ID", id)).isZero();
        verify(luuTru, times(2)).xoa(anyString());
    }
}
