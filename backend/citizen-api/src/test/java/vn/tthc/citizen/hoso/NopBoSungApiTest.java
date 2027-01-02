/* API nộp bổ sung hồ sơ (UT-219..UT-228) trên PostgreSQL thật; kho lưu trữ được giả lập. */
package vn.tthc.citizen.hoso;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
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
import vn.tthc.citizen.xacthuc.JwtService;
import vn.tthc.citizen.tep.LuuTruS3Service;
import vn.tthc.citizen.test.PostgresTestcontainer;
import vn.tthc.citizen.test.ToKhaiMau;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestcontainer.class)
@ActiveProfiles("test")
class NopBoSungApiTest {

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
        jdbc.update("DELETE FROM HO_SO WHERE TRANG_THAI = 'DRAFT'"); // mỗi test tính trần số nháp từ đầu
        congDan1 = bearer("001090000001");
        congDan2 = bearer("001090000002");
    }

    String bearer(String soCccd) {
        return "Bearer " + jwtService.phatHanh(users.findByTenDangNhap(soCccd).orElseThrow()).value();
    }

    String layId(ResultActions ketQua) throws Exception {
        return json.readTree(ketQua.andReturn().getResponse().getContentAsString()).get("id").asString();
    }

    String taoNhap(String maThuTuc) throws Exception {
        return layId(mvc.perform(post("/api/ho-so").header("Authorization", congDan1).contentType(MediaType.APPLICATION_JSON)
                .content("{\"maThuTuc\":\"" + maThuTuc + "\",\"duLieuToKhai\":" + ToKhaiMau.cua(maThuTuc) + "}")).andExpect(status().isCreated()));
    }

    ResultActions nop(String id) throws Exception {
        return mvc.perform(post("/api/ho-so/{id}/nop", id).header("Authorization", congDan1));
    }

    ResultActions nopBoSung(String token, String id, String body) throws Exception {
        var yeuCau = post("/api/ho-so/{id}/nop-bo-sung", id).header("Authorization", token);
        if (body != null) yeuCau.contentType(MediaType.APPLICATION_JSON).content(body);
        return mvc.perform(yeuCau);
    }

    ResultActions taiLen(String id, String maGiayTo) throws Exception {
        return mvc.perform(multipart("/api/ho-so/{id}/tep", id)
                .file(new MockMultipartFile("tep", "tep.pdf", "application/pdf", "%PDF-1.4".getBytes()))
                .param("maGiayTo", maGiayTo).header("Authorization", congDan1));
    }

    ResultActions xoaTep(String id, String idTep) throws Exception {
        return mvc.perform(delete("/api/ho-so/{id}/tep/{idTep}", id, idTep).header("Authorization", congDan1));
    }

    /** Như khi cán bộ tiếp nhận rồi yêu cầu bổ sung hồ sơ nộp 10 ngày trước. */
    void yeuCauBoSung(String id) {
        jdbc.update("""
                UPDATE HO_SO SET TRANG_THAI = 'NEED_SUPPLEMENT', GHI_CHU_CAN_BO = 'Ảnh mờ',
                       NGAY_NOP = NGAY_NOP - interval '10 days', HAN_GIAI_QUYET = HAN_GIAI_QUYET - 10 WHERE ID = ?::uuid""", id);
        jdbc.update("UPDATE TEP_HO_SO SET NGAY_TAI = NGAY_TAI - interval '10 days' WHERE ID_HO_SO = ?::uuid", id);
    }

    String taoHoSoCanBoSung() throws Exception {
        String id = taoNhap("TAM_VANG");
        nop(id).andExpect(status().isOk());
        yeuCauBoSung(id);
        return id;
    }

    Map<String, Object> docHoSo(String id) { return jdbc.queryForMap("SELECT * FROM HO_SO WHERE ID = ?::uuid", id); }

    int demLichSu(String id, String thaoTac) {
        return jdbc.queryForObject("SELECT count(*) FROM LICH_SU_HO_SO WHERE ID_HO_SO = ?::uuid AND THAO_TAC = ?",
                Integer.class, id, thaoTac);
    }

    @Test
    void UT_219_resubmit_keepsCode_recomputesDueDate_recordsHistory() throws Exception {
        String id = taoHoSoCanBoSung();
        Object maHoSo = docHoSo(id).get("MA_HO_SO");
        mvc.perform(put("/api/ho-so/{id}", id).header("Authorization", congDan1).contentType(MediaType.APPLICATION_JSON)
                .content("{\"duLieuToKhai\":" + ToKhaiMau.cua("TAM_VANG").replace("\"lyDoTamVang\":\"Mẫu\"", "\"lyDoTamVang\":\"B\"") + "}")).andExpect(status().isOk())
                .andExpect(jsonPath("$.trangThai").value("NEED_SUPPLEMENT"));

        nopBoSung(congDan1, id, "{\"ghiChu\":\" Đã sửa \"}").andExpect(status().isOk())
                .andExpect(jsonPath("$.trangThai").value("SUBMITTED"))
                .andExpect(jsonPath("$.maHoSo").value(maHoSo))
                .andExpect(jsonPath("$.hanGiaiQuyet").value(HoSoApiTest.hanSau(1)))
                .andExpect(jsonPath("$.duLieuToKhai.lyDoTamVang").value("B"))
                .andExpect(jsonPath("$.lichSu[2].thaoTac").value("RESUBMIT"))
                .andExpect(jsonPath("$.lichSu[2].trangThaiTruoc").value("NEED_SUPPLEMENT"))
                .andExpect(jsonPath("$.lichSu[2].trangThaiSau").value("SUBMITTED"))
                .andExpect(jsonPath("$.lichSu[2].ghiChu").value("Đã sửa"));
        assertThat(jdbc.queryForObject("SELECT NGAY_NOP > now() - interval '1 minute' FROM HO_SO WHERE ID = ?::uuid",
                Boolean.class, id)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"DRAFT", "SUBMITTED", "IN_REVIEW", "APPROVED", "REJECTED"})
    void UT_220_resubmit_otherStatus_returns409(String trangThai) throws Exception {
        String id = taoNhap("TAM_VANG");
        jdbc.update("UPDATE HO_SO SET TRANG_THAI = ? WHERE ID = ?::uuid", trangThai, id);
        nopBoSung(congDan1, id, null).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("MSG-E011"));
        assertThat(docHoSo(id)).containsEntry("TRANG_THAI", trangThai);
    }

    @Test
    void UT_221_resubmit_otherOwner_returns404() throws Exception {
        nopBoSung(congDan2, taoHoSoCanBoSung(), null).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("MSG-E010"));
    }

    @Test
    void UT_222_resubmit_noteLengthBoundary_andWithoutBody() throws Exception {
        String id = taoHoSoCanBoSung();
        nopBoSung(congDan1, id, "{\"ghiChu\":\"" + "a".repeat(1001) + "\"}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MSG-E006"))
                .andExpect(jsonPath("$.fields.ghiChu").value("Ghi chú phản hồi không được vượt quá 1000 ký tự."));
        nopBoSung(congDan1, id, "{\"ghiChu\":\"" + "a".repeat(1000) + "\"}").andExpect(status().isOk());
        nopBoSung(congDan1, taoHoSoCanBoSung(), null).andExpect(status().isOk())
                .andExpect(jsonPath("$.lichSu[2].ghiChu", nullValue()));
    }

    @Test
    void UT_223_deleteFile_onlyOfCurrentRound() throws Exception {
        String id = taoNhap("TAM_TRU");
        String tepCu = layId(taiLen(id, "CT01").andExpect(status().isCreated()));
        taiLen(id, "CHO_O_HOP_PHAP").andExpect(status().isCreated());
        nop(id).andExpect(status().isOk());
        yeuCauBoSung(id);

        String tepMoi = layId(taiLen(id, "CT01").andExpect(status().isCreated()));
        xoaTep(id, tepCu).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("MSG-E011"));
        verify(luuTru, never()).xoa(anyString());
        xoaTep(id, tepMoi).andExpect(status().isNoContent());
        nopBoSung(congDan1, id, null).andExpect(status().isOk()).andExpect(jsonPath("$.tepDinhKem.length()").value(2));
    }

    @Test
    void UT_224_upload_limitCountsOnlyCurrentRound() throws Exception {
        String id = taoNhap("TAM_TRU");
        for (int i = 0; i < 5; i++) taiLen(id, "CT01").andExpect(status().isCreated());
        taiLen(id, "CHO_O_HOP_PHAP").andExpect(status().isCreated());
        nop(id).andExpect(status().isOk());
        yeuCauBoSung(id);
        for (int i = 0; i < 5; i++) taiLen(id, "CT01").andExpect(status().isCreated());
        taiLen(id, "CT01").andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("MSG-E026"));
    }

    @Test
    void UT_225_resubmit_missingRequiredDocument_returns400() throws Exception {
        String id = taoNhap("TAM_TRU");
        jdbc.update("UPDATE HO_SO SET TRANG_THAI = 'NEED_SUPPLEMENT', NGAY_NOP = now() WHERE ID = ?::uuid", id);
        nopBoSung(congDan1, id, null).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MSG-E015")).andExpect(jsonPath("$.fields.CT01").exists());
        assertThat(docHoSo(id)).containsEntry("TRANG_THAI", "NEED_SUPPLEMENT");
    }

    @Test
    void UT_226_resubmit_inactiveProcedure_isAccepted() throws Exception {
        String id = taoHoSoCanBoSung();
        jdbc.update("UPDATE THU_TUC SET DANG_AP_DUNG = false WHERE MA_THU_TUC = 'TAM_VANG'");
        try {
            nopBoSung(congDan1, id, null).andExpect(status().isOk());
        } finally {
            jdbc.update("UPDATE THU_TUC SET DANG_AP_DUNG = true WHERE MA_THU_TUC = 'TAM_VANG'");
        }
    }

    @Test
    void UT_227_resubmit_twiceAtOnce_onlyOneSucceeds() throws Exception {
        String id = taoHoSoCanBoSung();
        Callable<Integer> gui = () -> nopBoSung(congDan1, id, null).andReturn().getResponse().getStatus();
        try (var luong = Executors.newFixedThreadPool(2)) {
            assertThat(luong.invokeAll(List.of(gui, gui))).extracting(Future::get).containsExactlyInAnyOrder(200, 409);
        }
        assertThat(demLichSu(id, "RESUBMIT")).isOne();
    }

    @Test
    void UT_228_firstSubmitApi_rejectsSupplement() throws Exception {
        String id = taoHoSoCanBoSung();
        Object maHoSo = docHoSo(id).get("MA_HO_SO");
        nop(id).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("MSG-E011"));
        assertThat(docHoSo(id)).containsEntry("MA_HO_SO", maHoSo).containsEntry("TRANG_THAI", "NEED_SUPPLEMENT");
    }

    @Test
    void resubmit_invalidForm_isRejectedAndStaysNeedSupplement() throws Exception {
        String id = taoHoSoCanBoSung();
        String toKhai = ToKhaiMau.cua("TAM_VANG").replace("\"lyDoTamVang\":\"Mẫu\"", "\"lyDoTamVang\":\"\"")
                .replace("\"hinhThucNhanKetQua\":\"NHAN_TRUC_TIEP\"", "\"hinhThucNhanKetQua\":\"GIA_TRI_BIA\"");
        mvc.perform(put("/api/ho-so/{id}", id).header("Authorization", congDan1).contentType(MediaType.APPLICATION_JSON)
                .content("{\"duLieuToKhai\":" + toKhai + "}")).andExpect(status().isOk());

        nopBoSung(congDan1, id, null).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MSG-E006"))
                .andExpect(jsonPath("$.fields['duLieuToKhai.lyDoTamVang']").exists())
                .andExpect(jsonPath("$.fields['duLieuToKhai.hinhThucNhanKetQua']").exists());
        assertThat(docHoSo(id).get("TRANG_THAI")).isEqualTo("NEED_SUPPLEMENT");
    }

    ResultActions guiBoSung(String id, String toKhai, List<String> xoaTep, MockMultipartFile... cacTep) throws Exception {
        String hoSo = json.writeValueAsString(Map.of("duLieuToKhai", json.readTree(toKhai), "xoaTep", xoaTep));
        var yeuCau = multipart("/api/ho-so/{id}/nop-bo-sung", id);
        yeuCau.file(new MockMultipartFile("hoSo", "", MediaType.APPLICATION_JSON_VALUE, hoSo.getBytes("UTF-8")));
        for (MockMultipartFile tep : cacTep) yeuCau.file(tep);
        return mvc.perform(yeuCau.header("Authorization", congDan1));
    }

    static MockMultipartFile tepPdf(String maGiayTo, int soByte) {
        return new MockMultipartFile(maGiayTo, "moi.pdf", "application/pdf", Arrays.copyOf(HoSoApiTest.PDF, soByte));
    }

    int demTep(String id) {
        return jdbc.queryForObject("SELECT count(*) FROM TEP_HO_SO WHERE ID_HO_SO = ?::uuid", Integer.class, id);
    }

    /** Hồ sơ TAM_TRU cần bổ sung, có một tệp CT01 của lượt trước. */
    String taoHoSoCoTepCu() throws Exception {
        String id = taoNhap("TAM_TRU");
        taiLen(id, "CT01").andExpect(status().isCreated());
        nop(id).andExpect(status().isOk());
        yeuCauBoSung(id);
        return id;
    }

    @Test
    void UT_280_oneRequestSavesFormAddsAndRemovesFiles() throws Exception {
        String id = taoHoSoCoTepCu();
        String tepThua = layId(taiLen(id, "CHO_O_HOP_PHAP").andExpect(status().isCreated()));

        guiBoSung(id, ToKhaiMau.cua("TAM_TRU"), List.of(tepThua), tepPdf("CHO_O_HOP_PHAP", 100))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.trangThai").value("SUBMITTED"))
                .andExpect(jsonPath("$.tepDinhKem.length()").value(2))
                .andExpect(jsonPath("$.tepDinhKem[?(@.id == '" + tepThua + "')]").isEmpty())
                .andExpect(jsonPath("$.lichSu[2].thaoTac").value("RESUBMIT"));
        verify(luuTru).xoa(anyString());
    }

    @Test
    void UT_281_filesOfAnEarlierRoundOrUnknownCannotBeRemoved() throws Exception {
        String id = taoHoSoCoTepCu();
        String tepCu = jdbc.queryForObject("SELECT ID FROM TEP_HO_SO WHERE ID_HO_SO = ?::uuid", String.class, id);

        guiBoSung(id, ToKhaiMau.cua("TAM_TRU"), List.of(tepCu))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("MSG-E011"));
        guiBoSung(id, ToKhaiMau.cua("TAM_TRU"), List.of(UUID.randomUUID().toString()))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("MSG-E010"));

        assertThat(demTep(id)).isEqualTo(1);
        verify(luuTru, never()).xoa(anyString());
    }

    @Test
    void UT_282_rejectedResubmitKeepsStatusAndFiles() throws Exception {
        String id = taoHoSoCoTepCu();
        jdbc.update("DELETE FROM TEP_HO_SO WHERE ID_HO_SO = ?::uuid", id);
        String tepBatBuoc = layId(taiLen(id, "CT01").andExpect(status().isCreated()));
        clearInvocations(luuTru);
        var chinMb = tepPdf("CHO_O_HOP_PHAP", 9 * 1024 * 1024);
        String toKhai = ToKhaiMau.cua("TAM_TRU");

        guiBoSung(id, toKhai, List.of(tepBatBuoc)).andExpect(jsonPath("$.code").value("MSG-E015"));
        guiBoSung(id, "{}", List.of()).andExpect(jsonPath("$.code").value("MSG-E006"));
        guiBoSung(id, toKhai, List.of(), chinMb, chinMb, chinMb).andExpect(jsonPath("$.code").value("MSG-E052"));

        assertThat(docHoSo(id)).containsEntry("TRANG_THAI", "NEED_SUPPLEMENT");
        assertThat(demTep(id)).isEqualTo(1);
        verify(luuTru, never()).ghi(anyString(), any(), anyString());
        verify(luuTru, never()).xoa(anyString());
    }

    @Test
    void UT_283_concurrentResubmitsLeaveNoOrphanFile() throws Exception {
        String id = taoHoSoCoTepCu();
        CyclicBarrier cungGhi = new CyclicBarrier(2);
        doAnswer(goi -> cungGhi.await(10, TimeUnit.SECONDS)).when(luuTru).ghi(anyString(), any(), anyString());
        clearInvocations(luuTru);
        try (var luong = Executors.newFixedThreadPool(2)) {
            Callable<Integer> gui = () -> guiBoSung(id, ToKhaiMau.cua("TAM_TRU"), List.of(), tepPdf("CT01", 100))
                    .andReturn().getResponse().getStatus();
            List<Integer> ketQua = new ArrayList<>();
            for (var viec : luong.invokeAll(List.of(gui, gui))) ketQua.add(viec.get());
            assertThat(ketQua).containsExactlyInAnyOrder(200, 409);
        }

        assertThat(demTep(id)).isEqualTo(2);
        assertThat(demLichSu(id, "RESUBMIT")).isEqualTo(1);
        verify(luuTru).xoa(anyString());
    }

    @Test
    void UT_297_removedFilesFreeTheLimitOfThisRound() throws Exception {
        String id = taoHoSoCoTepCu();
        String tepLuotNay = "";
        for (int i = 0; i < 5; i++) tepLuotNay = layId(taiLen(id, "CT01").andExpect(status().isCreated()));

        guiBoSung(id, ToKhaiMau.cua("TAM_TRU"), List.of(), tepPdf("CT01", 100))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("MSG-E026"));
        guiBoSung(id, ToKhaiMau.cua("TAM_TRU"), List.of(tepLuotNay), tepPdf("CT01", 100)).andExpect(status().isOk());

        assertThat(demTep(id)).isEqualTo(6);
    }

    @Test
    void UT_298_storageFailureKeepsStatusAndFilesToBeRemoved() throws Exception {
        String id = taoHoSoCoTepCu();
        String tepThua = layId(taiLen(id, "CHO_O_HOP_PHAP").andExpect(status().isCreated()));
        clearInvocations(luuTru);
        doNothing().doThrow(new LuuTruS3Exception("kho loi", null)).when(luuTru).ghi(anyString(), any(), anyString());

        guiBoSung(id, ToKhaiMau.cua("TAM_TRU"), List.of(tepThua), tepPdf("CT01", 100), tepPdf("CHO_O_HOP_PHAP", 100))
                .andExpect(status().isServiceUnavailable());

        assertThat(docHoSo(id)).containsEntry("TRANG_THAI", "NEED_SUPPLEMENT");
        assertThat(demTep(id)).isEqualTo(2);
        // Chỉ hai tệp mới bị xóa; tệp định bỏ vẫn còn.
        verify(luuTru, times(2)).xoa(anyString());
    }

    @Test
    void UT_299_resubmitOfAnotherCitizenIsNotFound() throws Exception {
        String id = taoHoSoCoTepCu();
        congDan1 = congDan2;

        guiBoSung(id, ToKhaiMau.cua("TAM_TRU"), List.of()).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("MSG-E010"));
    }
}
