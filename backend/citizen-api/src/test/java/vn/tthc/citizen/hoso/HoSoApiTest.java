/* API hồ sơ của người dân trên PostgreSQL thật (UT-025..UT-051, UT-053..UT-058, UT-172..UT-176, UT-178, UT-179, UT-230, UT-232, UT-233); kho lưu trữ được giả lập. */
package vn.tthc.citizen.hoso;

import vn.tthc.citizen.common.LuuTruS3Exception;
import vn.tthc.citizen.tep.GioiHanTepInterceptor;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.zaxxer.hikari.HikariDataSource;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import vn.tthc.citizen.config.TthcProperties;
import vn.tthc.citizen.taikhoan.NguoiDungRepository;
import vn.tthc.citizen.tep.TepHoSoRepository;
import vn.tthc.citizen.xacthuc.JwtService;
import vn.tthc.citizen.tep.DonTepMoCoiJob;
import vn.tthc.citizen.tep.LuuTruS3Service;
import vn.tthc.citizen.test.PostgresTestcontainer;
import vn.tthc.citizen.test.ToKhaiMau;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestcontainer.class)
@ActiveProfiles("test")
@ExtendWith(OutputCaptureExtension.class)
class HoSoApiTest {

    static final byte[] PDF = "%PDF-1.4\n%mau\n".getBytes();
    static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0};
    static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 0x10};

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;
    @Autowired HikariDataSource dataSource;
    @Autowired JwtService jwtService;
    @Autowired NguoiDungRepository users;
    @Autowired TepHoSoRepository tepHoSoRepository;
    @Autowired HoSoRepository hoSoRepository;
    @Autowired GioiHanTepInterceptor gioiHanTep;
    @Autowired TthcProperties props;
    @MockitoBean LuuTruS3Service luuTru;

    String congDan1;
    String congDan2;

    @BeforeEach
    void layToken() {
        // Hạn mong đợi chỉ tính cuối tuần; ngày lễ nạp sẵn được thử riêng.
        jdbc.update("DELETE FROM NGAY_NGHI_LE");
        jdbc.update("DELETE FROM HO_SO WHERE TRANG_THAI = 'DRAFT'"); // mỗi test tính trần số nháp từ đầu
        congDan1 = bearer("001090000001");
        congDan2 = bearer("001090000002");
    }

    String bearer(String soCccd) {
        return "Bearer " + jwtService.phatHanh(users.findByTenDangNhap(soCccd).orElseThrow()).value();
    }

    JsonNode docJson(ResultActions ketQua) throws Exception {
        return json.readTree(ketQua.andReturn().getResponse().getContentAsString());
    }

    ResultActions tao(String token, String body) throws Exception {
        return mvc.perform(post("/api/ho-so").header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    String taoNhap(String token, String maThuTuc) throws Exception {
        return docJson(tao(token, "{\"maThuTuc\":\"" + maThuTuc + "\",\"duLieuToKhai\":" + ToKhaiMau.cua(maThuTuc) + "}")
                .andExpect(status().isCreated())).get("id").asString();
    }

    ResultActions luu(String token, String id, String body) throws Exception {
        return mvc.perform(put("/api/ho-so/{id}", id).header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    ResultActions xem(String token, String id) throws Exception {
        return mvc.perform(get("/api/ho-so/{id}", id).header("Authorization", token));
    }

    ResultActions taiLen(String token, String id, String maGiayTo, String tenTep, byte[] noiDung) throws Exception {
        var yeuCau = multipart("/api/ho-so/{id}/tep", id);
        if (maGiayTo != null) yeuCau.param("maGiayTo", maGiayTo);
        if (tenTep != null) yeuCau.file(new MockMultipartFile("tep", tenTep, "application/octet-stream", noiDung));
        return mvc.perform(yeuCau.header("Authorization", token));
    }

    String themTep(String id, String maGiayTo) throws Exception {
        return docJson(taiLen(congDan1, id, maGiayTo, "tep.pdf", PDF).andExpect(status().isCreated())).get("id").asString();
    }

    ResultActions xoaTep(String token, String id, String idTep) throws Exception {
        return mvc.perform(delete("/api/ho-so/{id}/tep/{idTep}", id, idTep).header("Authorization", token));
    }

    ResultActions taiVe(String token, String id, String idTep) throws Exception {
        return mvc.perform(get("/api/ho-so/{id}/tep/{idTep}", id, idTep).header("Authorization", token));
    }

    int demTep(String id) {
        return jdbc.queryForObject("SELECT count(*) FROM TEP_HO_SO WHERE ID_HO_SO = ?::uuid", Integer.class, id);
    }

    ResultActions nop(String token, String id) throws Exception {
        return mvc.perform(post("/api/ho-so/{id}/nop", id).header("Authorization", token));
    }

    ResultActions lietKe(String token, String thamSo) throws Exception {
        return mvc.perform(get("/api/ho-so?" + thamSo).header("Authorization", token));
    }

    @ParameterizedTest
    @CsvSource({"GPLX, true", "TAM_TRU, false"})
    void UT_294_dossierTellsWhetherProcedureAllowsDrafts(String maThuTuc, boolean choLuuNhap) throws Exception {
        String id = taoNhap(congDan1, maThuTuc);

        xem(congDan1, id).andExpect(jsonPath("$.choLuuNhap").value(choLuuNhap));
        lietKe(congDan1, "trangThai=DRAFT&maThuTuc=" + maThuTuc)
                .andExpect(jsonPath("$.danhSach[0].choLuuNhap").value(choLuuNhap));
    }

    static LocalDate homNay() { return LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")); }

    /** Bảng ngày nghỉ lễ chưa có dữ liệu nên chỉ bỏ thứ bảy, chủ nhật. */
    static String hanSau(int soNgay) {
        LocalDate ngay = homNay();
        while (soNgay > 0) {
            ngay = ngay.plusDays(1);
            if (ngay.getDayOfWeek() != DayOfWeek.SATURDAY && ngay.getDayOfWeek() != DayOfWeek.SUNDAY) soNgay--;
        }
        return ngay.toString();
    }

    void danhDauDaNop(String id) {
        jdbc.update("UPDATE HO_SO SET TRANG_THAI = 'SUBMITTED' WHERE ID = ?::uuid", id);
    }

    @Test
    void UT_025_create_returnsDraftWithCreateEvent() throws Exception {
        int phienBan = jdbc.queryForObject("SELECT PHIEN_BAN FROM THU_TUC WHERE MA_THU_TUC = 'TAM_TRU'", Integer.class);
        String id = docJson(tao(congDan1, "{\"maThuTuc\":\"TAM_TRU\",\"duLieuToKhai\":{\"hoTen\":\"A\"}}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.trangThai").value("DRAFT"))
                .andExpect(jsonPath("$.maHoSo", nullValue()))
                .andExpect(jsonPath("$.phienBanBieuMau").value(phienBan))
                .andExpect(jsonPath("$.duLieuToKhai.hoTen").value("A"))
                .andExpect(jsonPath("$.bieuMau.components").isArray())
                .andExpect(jsonPath("$.lichSu[0].thaoTac").value("CREATE"))
                .andExpect(jsonPath("$.lichSu[0].trangThaiSau").value("DRAFT"))
                .andExpect(jsonPath("$.lichSu[0].tenNguoiThucHien").value("Nguyễn Văn An"))).get("id").asString();
        xem(congDan1, id).andExpect(status().isOk()).andExpect(jsonPath("$.duLieuToKhai.hoTen").value("A"));
    }

    @Test
    void UT_026_create_invalidInput_returnsFieldErrors() throws Exception {
        tao(congDan1, "{\"duLieuToKhai\":[1]}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MSG-E006"))
                .andExpect(jsonPath("$.fields.maThuTuc").value("Vui lòng chọn thủ tục."))
                .andExpect(jsonPath("$.fields.duLieuToKhai").value("Dữ liệu tờ khai không đúng định dạng."));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{\"maThuTuc\":\"a\\u0000b\"}", "{\"maThuTuc\":\"TAM_TRU\",\"duLieuToKhai\":{\"hoTen\":\"a\\u0000b\"}}"})
    void create_nulCharacter_returns400(String body) throws Exception {
        tao(congDan1, body).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("MSG-E006"));
    }

    @Test
    void UT_027_create_unknownOrInactiveProcedure_returns404() throws Exception {
        tao(congDan1, "{\"maThuTuc\":\"KHONG_CO\"}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("MSG-E010"))
                .andExpect(jsonPath("$.message").value("Không tìm thấy thủ tục."));
        jdbc.update("UPDATE THU_TUC SET DANG_AP_DUNG = FALSE WHERE MA_THU_TUC = 'THUONG_TRU'");
        try {
            tao(congDan1, "{\"maThuTuc\":\"THUONG_TRU\"}")
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("MSG-E010"))
                    .andExpect(jsonPath("$.message").value("Không tìm thấy thủ tục."));
        } finally {
            jdbc.update("UPDATE THU_TUC SET DANG_AP_DUNG = TRUE WHERE MA_THU_TUC = 'THUONG_TRU'");
        }
    }

    @Test
    void UT_028_create_withoutToken_returns401() throws Exception {
        mvc.perform(post("/api/ho-so").contentType(MediaType.APPLICATION_JSON).content("{\"maThuTuc\":\"TAM_TRU\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void UT_029_update_savesFormData() throws Exception {
        String id = taoNhap(congDan1, "TAM_TRU");
        luu(congDan1, id, "{\"duLieuToKhai\":{\"hoTen\":\"B\"}}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.duLieuToKhai.hoTen").value("B"));
        assertThat(jdbc.queryForObject("""
                SELECT DU_LIEU_TO_KHAI ->> 'hoTen' = 'B' AND NGAY_SUA >= NGAY_TAO FROM HO_SO WHERE ID = ?::uuid
                """, Boolean.class, id)).isTrue();
    }

    @Test
    void UT_030_update_otherOwnerOrInvalidId_returns404() throws Exception {
        for (String id : new String[] {taoNhap(congDan1, "TAM_TRU"), "abc"}) {
            luu(congDan2, id, "{\"duLieuToKhai\":{}}")
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.message").value("Không tìm thấy hồ sơ."));
        }
    }

    @Test
    void UT_031_update_submitted_returns409() throws Exception {
        String id = taoNhap(congDan1, "TAM_TRU");
        danhDauDaNop(id);
        luu(congDan1, id, "{\"duLieuToKhai\":{}}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MSG-E011"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"duLieuToKhai\":null}", "{\"duLieuToKhai\":\"x\"}"})
    void UT_032_update_invalidFormData_returns400(String body) throws Exception {
        luu(congDan1, taoNhap(congDan1, "TAM_TRU"), body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MSG-E006"))
                .andExpect(jsonPath("$.fields.duLieuToKhai").exists());
    }

    @Test
    void UT_033_upload_storesObjectAndRow() throws Exception {
        String id = taoNhap(congDan1, "TAM_TRU");
        String idTep = docJson(taiLen(congDan1, id, "CT01", "C:\\thu muc\\to-khai.pdf", PDF)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.loaiTep").value("application/pdf"))
                .andExpect(jsonPath("$.dungLuong").value(PDF.length))
                .andExpect(jsonPath("$.tenTep").value("to-khai.pdf"))).get("id").asString();
        verify(luuTru).ghi(eq("applications/" + id + "/" + idTep + ".pdf"), any(), eq("application/pdf"));
        xem(congDan1, id).andExpect(jsonPath("$.tepDinhKem[0].id").value(idTep));
    }

    @Test
    void UT_034_upload_missingOrUnknownDocCode_returns400() throws Exception {
        String id = taoNhap(congDan1, "TAM_TRU");
        taiLen(congDan1, id, null, "a.pdf", PDF).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Vui lòng chọn thành phần hồ sơ."));
        taiLen(congDan1, id, "KHONG_CO", "a.pdf", PDF).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MSG-E014"));
    }

    @Test
    void UT_035_upload_missingOrEmptyFile_returns400() throws Exception {
        String id = taoNhap(congDan1, "TAM_TRU");
        taiLen(congDan1, id, "CT01", null, null).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Vui lòng chọn tệp."));
        taiLen(congDan1, id, "CT01", "a.pdf", new byte[0]).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Vui lòng chọn tệp."));
    }

    @Test
    void UT_036_upload_wrongTypeOrFakeContent_returns400() throws Exception {
        String id = taoNhap(congDan1, "TAM_TRU");
        Object[][] truongHop = {{"a.docx", PDF}, {"gia.pdf", PNG}, {"anh.png", PDF}, {"khong-duoi", PDF},
                {"a.pdf", "MZ".getBytes()}};
        for (Object[] t : truongHop) {
            taiLen(congDan1, id, "CT01", (String) t[0], (byte[]) t[1]).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("MSG-E012"))
                    .andExpect(jsonPath("$.message").value("Chỉ chấp nhận tệp PDF, JPG, JPEG, PNG."));
        }
    }

    @Test
    void UT_037_upload_sizeBoundary() throws Exception {
        String id = taoNhap(congDan1, "TAM_TRU");
        taiLen(congDan1, id, "CT01", "dung.pdf", Arrays.copyOf(PDF, 10 * 1024 * 1024)).andExpect(status().isCreated());
        taiLen(congDan1, id, "CT01", "vuot.pdf", Arrays.copyOf(PDF, 10 * 1024 * 1024 + 1))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Tệp không được vượt quá 10 MB."));
    }

    @Test
    void UT_038_upload_usesRulesOfTheDocument() throws Exception {
        String id = taoNhap(congDan1, "GPLX");
        taiLen(congDan1, id, "ANH_CHAN_DUNG_3X4", "anh.pdf", PDF).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Chỉ chấp nhận tệp JPG, JPEG, PNG."));
        taiLen(congDan1, id, "ANH_CHAN_DUNG_3X4", "anh.png", Arrays.copyOf(PNG, 700 * 1024))
                .andExpect(status().isCreated());
        taiLen(congDan1, id, "ANH_CHAN_DUNG_3X4", "anh.png", Arrays.copyOf(PNG, 700 * 1024 + 1))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Tệp không được vượt quá 700 KB."));
    }

    @Test
    void UT_039_upload_submittedOrOtherOwner_isRejected() throws Exception {
        String id = taoNhap(congDan1, "TAM_TRU");
        taiLen(congDan2, id, "CT01", "a.pdf", PDF).andExpect(status().isNotFound());
        danhDauDaNop(id);
        taiLen(congDan1, id, "CT01", "a.pdf", PDF).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MSG-E011"));
    }

    @Test
    void upload_submittedWhileStoring_returns409WithoutRowOrObject() throws Exception {
        String id = taoNhap(congDan1, "TAM_TRU");
        doAnswer(goi -> {
            danhDauDaNop(id);
            return null;
        }).when(luuTru).ghi(any(), any(), any());
        taiLen(congDan1, id, "CT01", "tep.pdf", PDF).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MSG-E011"));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM TEP_HO_SO WHERE ID_HO_SO = ?::uuid", Integer.class, id)).isZero();
        verify(luuTru).xoa(any());
    }

    @Test
    void UT_170_upload_overFiveFilesOfOneDocument_returns400UntilOneIsDeleted() throws Exception {
        String id = taoNhap(congDan1, "TAM_TRU");
        String idTep = themTep(id, "CT01");
        for (int i = 0; i < 4; i++) themTep(id, "CT01");

        taiLen(congDan1, id, "CT01", "a.pdf", PDF).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MSG-E026"))
                .andExpect(jsonPath("$.message").value("Mỗi loại giấy tờ chỉ được đính kèm tối đa 5 tệp."));
        assertThat(demTep(id)).isEqualTo(5);
        verify(luuTru, org.mockito.Mockito.times(5)).ghi(any(), any(), any()); // tệp thứ 6 không tới kho

        themTep(id, "CHO_O_HOP_PHAP");
        xoaTep(congDan1, id, idTep).andExpect(status().isNoContent());
        themTep(id, "CT01");
    }

    @Test
    void UT_171_upload_twoAtOnceWithOneSlotLeft_acceptsOnlyOne() throws Exception {
        String id = taoNhap(congDan1, "TAM_TRU");
        for (int i = 0; i < 4; i++) themTep(id, "CT01");
        CyclicBarrier cungLuc = new CyclicBarrier(2);
        doAnswer(goi -> {
            cungLuc.await(10, TimeUnit.SECONDS);
            return null;
        }).when(luuTru).ghi(any(), any(), any());

        Callable<Integer> taiMotTep = () -> taiLen(congDan1, id, "CT01", "a.pdf", PDF).andReturn().getResponse().getStatus();
        try (var luong = Executors.newFixedThreadPool(2)) {
            assertThat(luong.invokeAll(List.of(taiMotTep, taiMotTep))).extracting(Future::get)
                    .containsExactlyInAnyOrder(201, 400);
        }
        assertThat(demTep(id)).isEqualTo(5);
    }

    @Test
    void UT_178_upload_holdsNoDatabaseConnectionWhileStoring() throws Exception {
        String id = taoNhap(congDan1, "TAM_TRU");
        AtomicInteger soKetNoi = new AtomicInteger(-1);
        doAnswer(goi -> {
            soKetNoi.set(dataSource.getHikariPoolMXBean().getActiveConnections());
            return null;
        }).when(luuTru).ghi(any(), any(), any());
        themTep(id, "CT01");
        assertThat(soKetNoi).hasValue(0);
    }

    @Test
    void UT_230_fileLimit_returns503WhenFullAndReleasesSlots() throws Exception {
        String id = taoNhap(congDan1, "TAM_TRU");
        var yeuCauKhac = new MockHttpServletRequest("GET", "/");
        int soLuotDaChiem = props.storage().maxConcurrentFiles() - 1;
        for (int i = 0; i < soLuotDaChiem; i++) gioiHanTep.preHandle(yeuCauKhac, null, null);
        try {
            // Chỉ còn 1 lượt: lần tải lỗi và lần tải thành công đều phải trả lại lượt.
            taiLen(congDan1, id, "KHONG_CO", "a.pdf", PDF).andExpect(status().isBadRequest());
            String idTep = themTep(id, "CT01");
            gioiHanTep.preHandle(yeuCauKhac, null, null);
            soLuotDaChiem++;
            taiLen(congDan1, id, "CT01", "a.pdf", PDF).andExpect(status().isServiceUnavailable())
                    .andExpect(jsonPath("$.code").value("MSG-E999"));
            assertThat(demTep(id)).isEqualTo(1);
            xoaTep(congDan1, id, idTep).andExpect(status().isNoContent());
        } finally {
            for (int i = 0; i < soLuotDaChiem; i++) gioiHanTep.afterCompletion(yeuCauKhac, null, null, null);
        }
        themTep(id, "CT01");
    }

    DonTepMoCoiJob taoJobDonTep(Instant hienTai) {
        return new DonTepMoCoiJob(luuTru, tepHoSoRepository, hoSoRepository, Clock.fixed(hienTai, ZoneOffset.UTC));
    }

    @Test
    void UT_232_cleanup_deletesOnlyOrphansOfKnownApplications() throws Exception {
        String id = taoNhap(congDan1, "TAM_TRU");
        String khoaDangDung = "applications/" + id + "/" + themTep(id, "CT01") + ".pdf";
        String khoaMoCoi = "applications/" + id + "/" + UUID.randomUUID() + ".pdf";
        String khoaMoiTruongKhac = "applications/" + UUID.randomUUID() + "/" + UUID.randomUUID() + ".pdf";
        when(luuTru.layKhoaGhiTruoc(Instant.parse("2026-12-28T08:00:00Z")))
                .thenReturn(List.of(khoaDangDung, khoaMoCoi, khoaMoiTruongKhac));
        taoJobDonTep(Instant.parse("2026-12-28T10:00:00Z")).chay();
        verify(luuTru).xoa(khoaMoCoi);
        verify(luuTru, never()).xoa(khoaDangDung);
        verify(luuTru, never()).xoa(khoaMoiTruongKhac);
    }

    @Test
    void cleanup_removesFilesLeftBehindByDeletedDraft() throws Exception {
        String id = taoNhap(congDan1, "TAM_TRU");
        String khoa = "applications/" + id + "/" + themTep(id, "CT01") + ".pdf";
        doThrow(new LuuTruS3Exception("down", null)).when(luuTru).xoa(khoa);
        xoa(congDan1, id).andExpect(status().isNoContent());

        reset(luuTru);
        when(luuTru.layKhoaGhiTruoc(any())).thenReturn(List.of(khoa));
        taoJobDonTep(Instant.now()).chay();
        verify(luuTru).xoa(khoa);
    }

    @Test
    void UT_233_cleanup_storageFailure_isLogged(CapturedOutput log) {
        when(luuTru.layKhoaGhiTruoc(any())).thenThrow(new LuuTruS3Exception("S3 down", null));
        taoJobDonTep(Instant.now()).chay();
        assertThat(log).contains("document.orphans.failed");
    }

    @Test
    void UT_040_upload_storageFailure_returns503WithoutRow() throws Exception {
        String id = taoNhap(congDan1, "TAM_TRU");
        doThrow(new LuuTruS3Exception("S3 down", null)).when(luuTru).ghi(anyString(), any(), anyString());
        taiLen(congDan1, id, "CT01", "a.pdf", PDF).andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("MSG-E999"));
        assertThat(demTep(id)).isZero();
    }

    @Test
    void UT_041_upload_uppercaseExtension() throws Exception {
        String id = taoNhap(congDan1, "TAM_TRU");
        taiLen(congDan1, id, "CT01", "anh.JPG", JPEG).andExpect(status().isCreated())
                .andExpect(jsonPath("$.loaiTep").value("image/jpeg"));
    }

    @Test
    void UT_042_deleteFile_removesRowAndObject() throws Exception {
        String id = taoNhap(congDan1, "TAM_TRU");
        String idTep = themTep(id, "CT01");
        xoaTep(congDan1, id, idTep).andExpect(status().isNoContent());
        assertThat(demTep(id)).isZero();
        verify(luuTru).xoa("applications/" + id + "/" + idTep + ".pdf");
    }

    @Test
    void UT_043_deleteFile_ofOtherApplicationOrUnknown_returns404() throws Exception {
        String idTepKhac = themTep(taoNhap(congDan1, "TAM_TRU"), "CT01");
        String id = taoNhap(congDan1, "TAM_VANG");
        for (String idTep : new String[] {idTepKhac, UUID.randomUUID().toString(), "abc"}) {
            xoaTep(congDan1, id, idTep).andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.message").value("Không tìm thấy tệp đính kèm."));
        }
    }

    @Test
    void UT_044_deleteFile_submittedIs409_storageFailureStillDeletes() throws Exception {
        String id = taoNhap(congDan1, "TAM_TRU");
        String idTep = themTep(id, "CT01");
        doThrow(new LuuTruS3Exception("S3 down", null)).when(luuTru).xoa(anyString());
        xoaTep(congDan1, id, idTep).andExpect(status().isNoContent());
        assertThat(demTep(id)).isZero();

        String idTepDaNop = themTep(id, "CT01");
        danhDauDaNop(id);
        xoaTep(congDan1, id, idTepDaNop).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MSG-E011"));
        assertThat(demTep(id)).isEqualTo(1);
    }

    @Test
    void UT_179_deleteFile_isCommittedAndHoldsNoDatabaseConnectionBeforeObjectIsRemoved() throws Exception {
        String id = taoNhap(congDan1, "TAM_TRU");
        String idTep = themTep(id, "CT01");
        AtomicInteger soKetNoi = new AtomicInteger(-1);
        AtomicInteger soTep = new AtomicInteger(-1);
        doAnswer(goi -> {
            soKetNoi.set(dataSource.getHikariPoolMXBean().getActiveConnections());
            soTep.set(demTep(id));
            return null;
        }).when(luuTru).xoa(any());
        xoaTep(congDan1, id, idTep).andExpect(status().isNoContent());
        assertThat(soKetNoi).hasValue(0);
        assertThat(soTep).hasValue(0);
    }

    @Test
    void UT_045_download_returnsBytesAndSafeHeaders() throws Exception {
        String id = taoNhap(congDan1, "TAM_TRU");
        String idTep = docJson(taiLen(congDan1, id, "CT01", "Tờ khai CT01.pdf", PDF)).get("id").asString();
        when(luuTru.doc(anyString())).thenAnswer(goi -> new java.io.ByteArrayInputStream(PDF));
        taiVe(congDan1, id, idTep).andExpect(status().isOk())
                .andExpect(content().bytes(PDF))
                .andExpect(header().string("Content-Type", "application/pdf"))
                .andExpect(header().string("Content-Disposition",
                        containsString("filename*=UTF-8''T%E1%BB%9D%20khai%20CT01.pdf")))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"));
    }

    @Test
    void UT_046_download_otherOwner_returns404() throws Exception {
        String id = taoNhap(congDan1, "TAM_TRU");
        taiVe(congDan2, id, themTep(id, "CT01")).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("MSG-E010"));
    }

    @Test
    void UT_047_submit_missingRequiredDocument_returnsFieldErrors() throws Exception {
        String id = taoNhap(congDan1, "TAM_TRU");
        themTep(id, "CHO_O_HOP_PHAP");
        nop(congDan1, id).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MSG-E015"))
                .andExpect(jsonPath("$.message").value("Hồ sơ còn thiếu giấy tờ bắt buộc."))
                .andExpect(jsonPath("$.fields.CT01", containsString("Vui lòng đính kèm")))
                .andExpect(jsonPath("$.fields.CHO_O_HOP_PHAP").doesNotExist())
                .andExpect(jsonPath("$.fields.QUAN_HE_NHAN_THAN").doesNotExist());
        xem(congDan1, id).andExpect(jsonPath("$.trangThai").value("DRAFT")).andExpect(jsonPath("$.maHoSo", nullValue()));
    }

    @Test
    void UT_048_UT_049_UT_057_submit_setsCodeAndDueDate_onlyOnce() throws Exception {
        String id = taoNhap(congDan1, "TAM_TRU");
        themTep(id, "CT01");
        themTep(id, "CHO_O_HOP_PHAP");
        String maHoSo = docJson(nop(congDan1, id).andExpect(status().isOk())
                .andExpect(jsonPath("$.trangThai").value("SUBMITTED"))
                .andExpect(jsonPath("$.ngayNop").isNotEmpty())
                .andExpect(jsonPath("$.hanGiaiQuyet").value(hanSau(3)))
                .andExpect(jsonPath("$.lichSu[1].trangThaiTruoc").value("DRAFT"))
                .andExpect(jsonPath("$.lichSu[1].trangThaiSau").value("SUBMITTED"))).get("maHoSo").asString();
        assertThat(maHoSo).matches("HS-" + homNay().format(DateTimeFormatter.BASIC_ISO_DATE) + "-\\d{6}");

        nop(congDan1, id).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("MSG-E011"));
        xem(congDan1, id).andExpect(status().isOk())
                .andExpect(jsonPath("$.maHoSo").value(maHoSo))
                .andExpect(jsonPath("$.giayToYeuCau", hasSize(3)))
                .andExpect(jsonPath("$.tepDinhKem[*].maGiayTo", contains("CT01", "CHO_O_HOP_PHAP")))
                .andExpect(jsonPath("$.lichSu[*].thaoTac", contains("CREATE", "SUBMIT")));
    }

    @Test
    void UT_050_UT_051_submit_withoutDocuments_codesIncrease() throws Exception {
        int[] soThuTu = new int[2];
        for (int i = 0; i < 2; i++) {
            String maHoSo = docJson(nop(congDan1, taoNhap(congDan1, "TAM_VANG")).andExpect(status().isOk())
                    .andExpect(jsonPath("$.hanGiaiQuyet").value(hanSau(1)))).get("maHoSo").asString();
            soThuTu[i] = Integer.parseInt(maHoSo.substring(maHoSo.lastIndexOf('-') + 1));
        }
        assertThat(soThuTu[1]).isEqualTo(soThuTu[0] + 1);
    }

    @Test
    void thuongTru_createUploadCt01AndSubmit_setsDueDate7Days() throws Exception {
        String id = taoNhap(congDan1, "THUONG_TRU");
        nop(congDan1, id).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MSG-E015"))
                .andExpect(jsonPath("$.fields.CT01", containsString("Vui lòng đính kèm")));
        themTep(id, "CT01");
        String maHoSo = docJson(nop(congDan1, id).andExpect(status().isOk())
                .andExpect(jsonPath("$.trangThai").value("SUBMITTED"))
                .andExpect(jsonPath("$.hanGiaiQuyet").value(hanSau(7)))).get("maHoSo").asString();
        xem(congDan1, id).andExpect(status().isOk())
                .andExpect(jsonPath("$.maHoSo").value(maHoSo))
                .andExpect(jsonPath("$.giayToYeuCau", hasSize(4)))
                .andExpect(jsonPath("$.tepDinhKem[*].maGiayTo", contains("CT01")))
                .andExpect(jsonPath("$.lichSu[*].thaoTac", contains("CREATE", "SUBMIT")));
    }

    @Test
    void UT_053_submit_logsWithoutPersonalData(CapturedOutput output) throws Exception {
        String toKhai = "{\"duLieuToKhai\":" + ToKhaiMau.cua("TAM_VANG").replace("001090000001", "001090009999") + "}";
        String id = docJson(tao(congDan1, "{\"maThuTuc\":\"TAM_VANG\"," + toKhai.substring(1))).get("id").asString();
        luu(congDan1, id, toKhai);
        nop(congDan1, id).andExpect(status().isOk());
        assertThat(output).contains("application.submitted id=" + id).doesNotContain("001090009999");
    }

    @Test
    void UT_270_submit_incompleteOrImpossibleForm_isRejectedAndStaysDraft() throws Exception {
        String toKhai = ToKhaiMau.cua("TAM_VANG").replaceFirst("\"tamVangDenNgay\":\"[^\"]+\"", "\"tamVangDenNgay\":\"2000-01-01\"")
                .replace("\"lyDoTamVang\":\"Mẫu\"", "\"lyDoTamVang\":\"\"");
        String id = docJson(tao(congDan1, "{\"maThuTuc\":\"TAM_VANG\",\"duLieuToKhai\":" + toKhai + "}")).get("id").asString();
        nop(congDan1, id).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MSG-E006"))
                .andExpect(jsonPath("$.fields['duLieuToKhai.lyDoTamVang']").exists())
                .andExpect(jsonPath("$.fields['duLieuToKhai.tamVangDenNgay']").exists());
        xem(congDan1, id).andExpect(jsonPath("$.trangThai").value("DRAFT")).andExpect(jsonPath("$.maHoSo").value(nullValue()));
    }

    @Test
    void draft_oversizedForm_isRejectedOnCreateAndUpdate() throws Exception {
        String quaLon = "{\"ghiChu\":\"" + "a".repeat(HoSoService.SO_KY_TU_TO_KHAI_TOI_DA) + "\"}";
        tao(congDan1, "{\"maThuTuc\":\"TAM_VANG\",\"duLieuToKhai\":" + quaLon + "}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.duLieuToKhai").exists());
        String id = taoNhap(congDan1, "TAM_VANG");
        mvc.perform(put("/api/ho-so/{id}", id).header("Authorization", congDan1).contentType(MediaType.APPLICATION_JSON)
                .content("{\"duLieuToKhai\":" + quaLon + "}")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.duLieuToKhai").exists());
    }

    @Test
    void lockedFields_areSetByServer() throws Exception {
        String toKhai = ToKhaiMau.cua("TAM_TRU").replaceFirst("\\{", "{\"trangThaiXacNhan\":\"Đã xác nhận\",");
        String id = docJson(tao(congDan1, "{\"maThuTuc\":\"TAM_TRU\",\"duLieuToKhai\":" + toKhai + "}")).get("id").asString();
        xem(congDan1, id).andExpect(jsonPath("$.duLieuToKhai.trangThaiXacNhan").value("Chưa gửi"));
        mvc.perform(put("/api/ho-so/{id}", id).header("Authorization", congDan1).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"duLieuToKhai\":" + toKhai + "}")).andExpect(status().isOk())
                .andExpect(jsonPath("$.duLieuToKhai.trangThaiXacNhan").value("Chưa gửi"));
    }

    @Test
    void create_secondDraftOfSameProcedure_returns409_untilSubmitted() throws Exception {
        String id = taoNhap(congDan1, "TAM_VANG");
        String body = "{\"maThuTuc\":\"TAM_VANG\",\"duLieuToKhai\":{}}";
        tao(congDan1, body).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("MSG-E038"));
        taoNhap(congDan1, "TAM_TRU");
        taoNhap(congDan2, "TAM_VANG");
        nop(congDan1, id).andExpect(status().isOk());
        tao(congDan1, body).andExpect(status().isCreated());
    }

    ResultActions xoa(String token, String id) throws Exception {
        return mvc.perform(delete("/api/ho-so/{id}", id).header("Authorization", token));
    }

    int dem(String sql, String id) { return jdbc.queryForObject(sql, Integer.class, id); }

    @Test
    void deleteDraft_removesRowsAndStoredFiles_andWritesAudit() throws Exception {
        String id = taoNhap(congDan1, "TAM_TRU");
        taiLen(congDan1, id, "CT01", "a.pdf", PDF).andExpect(status().isCreated());

        xoa(congDan1, id).andExpect(status().isNoContent());

        assertThat(dem("SELECT count(*) FROM HO_SO WHERE ID = ?::uuid", id)).isZero();
        assertThat(dem("SELECT count(*) FROM TEP_HO_SO WHERE ID_HO_SO = ?::uuid", id)).isZero();
        assertThat(dem("SELECT count(*) FROM NHAT_KY_THAO_TAC WHERE ID_DOI_TUONG = ?::uuid AND THAO_TAC = 'APPLICATION_DELETE'", id))
                .isEqualTo(1);
        verify(luuTru).xoa(anyString());
        xoa(congDan1, id).andExpect(status().isNotFound());
    }

    @Test
    void deleteDraft_whenStorageFails_stillDeletesDossier() throws Exception {
        String id = taoNhap(congDan1, "TAM_TRU");
        taiLen(congDan1, id, "CT01", "a.pdf", PDF).andExpect(status().isCreated());
        doThrow(new LuuTruS3Exception("down", null)).when(luuTru).xoa(anyString());

        xoa(congDan1, id).andExpect(status().isNoContent());
        assertThat(dem("SELECT count(*) FROM HO_SO WHERE ID = ?::uuid", id)).isZero();
    }

    @Test
    void deleteDraft_otherOwner_orBadId_isRejectedAndKept() throws Exception {
        String id = taoNhap(congDan1, "TAM_VANG");
        xoa(congDan2, id).andExpect(status().isNotFound());
        xoa(congDan1, "khong-phai-uuid").andExpect(status().is4xxClientError());
        mvc.perform(delete("/api/ho-so/{id}", id)).andExpect(status().isUnauthorized());
        assertThat(dem("SELECT count(*) FROM HO_SO WHERE ID = ?::uuid", id)).isEqualTo(1);
    }

    @ParameterizedTest
    @ValueSource(strings = {"SUBMITTED", "NEED_SUPPLEMENT", "IN_REVIEW", "APPROVED", "REJECTED"})
    void deleteDraft_afterSubmission_returns409(String trangThai) throws Exception {
        String id = taoNhap(congDan1, "TAM_VANG");
        nop(congDan1, id).andExpect(status().isOk());
        jdbc.update("UPDATE HO_SO SET TRANG_THAI = ? WHERE ID = ?::uuid", trangThai, id);

        xoa(congDan1, id).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("MSG-E011"));
        assertThat(dem("SELECT count(*) FROM HO_SO WHERE ID = ?::uuid", id)).isEqualTo(1);
    }

    @Test
    void create_concurrently_keepsOnlyOneDraft() throws Exception {
        String body = "{\"maThuTuc\":\"TAM_VANG\",\"duLieuToKhai\":{}}";
        var chan = new CyclicBarrier(4);
        try (var nhom = Executors.newFixedThreadPool(4)) {
            Callable<Integer> goi = () -> {
                chan.await(5, TimeUnit.SECONDS);
                return tao(congDan1, body).andReturn().getResponse().getStatus();
            };
            var ketQua = nhom.invokeAll(List.of(goi, goi, goi, goi)).stream().map(f -> {
                try {
                    return f.get();
                } catch (Exception e) {
                    throw new AssertionError(e);
                }
            }).toList();
            assertThat(ketQua).containsExactlyInAnyOrder(201, 409, 409, 409);
        }
    }

    @Test
    void submit_otherOwner_returns404() throws Exception {
        nop(congDan2, taoNhap(congDan1, "TAM_VANG")).andExpect(status().isNotFound());
    }

    @Test
    void UT_054_list_onlyMine_newestFirst_paged() throws Exception {
        String cuaNguoiKhac = taoNhap(congDan1, "TAM_TRU");
        taoNhap(congDan2, "TAM_VANG");
        taoNhap(congDan2, "GPLX");
        String moiNhat = taoNhap(congDan2, "TAM_TRU");
        lietKe(congDan2, "kichThuoc=2").andExpect(status().isOk())
                .andExpect(jsonPath("$.danhSach", hasSize(2)))
                .andExpect(jsonPath("$.danhSach[0].id").value(moiNhat))
                .andExpect(jsonPath("$.danhSach[0].tenThuTuc").value("Đăng ký tạm trú"));
        lietKe(congDan2, "kichThuoc=2&trang=1").andExpect(jsonPath("$.trang").value(1))
                .andExpect(jsonPath("$.danhSach[0].id", not(moiNhat)));
        lietKe(congDan2, "kichThuoc=100").andExpect(content().string(not(containsString(cuaNguoiKhac))));
    }

    @Test
    void UT_055_list_filters() throws Exception {
        String idNhap = taoNhap(congDan2, "TAM_TRU");
        String idDaNop = taoNhap(congDan2, "TAM_VANG");
        String maHoSo = docJson(nop(congDan2, idDaNop)).get("maHoSo").asString();
        lietKe(congDan2, "trangThai=SUBMITTED").andExpect(jsonPath("$.danhSach[*].trangThai", not(hasItem("DRAFT"))));
        lietKe(congDan2, "maThuTuc=TAM_TRU&trangThai=DRAFT&kichThuoc=1")
                .andExpect(jsonPath("$.danhSach[0].id").value(idNhap));
        lietKe(congDan2, "maHoSo=" + maHoSo).andExpect(jsonPath("$.tongSo").value(1))
                .andExpect(jsonPath("$.danhSach[0].id").value(idDaNop));
    }

    @Test
    void UT_056_list_invalidParams_returnsFieldErrors() throws Exception {
        lietKe(congDan1, "trangThai=ABC&trang=-1&kichThuoc=101").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MSG-E006"))
                .andExpect(jsonPath("$.fields.trangThai").value("Trạng thái không đúng định dạng."))
                .andExpect(jsonPath("$.fields.trang").exists())
                .andExpect(jsonPath("$.fields.kichThuoc").exists());
    }

    @Test
    void UT_172_submit_twiceAtOnce_acceptsOnlyOne() throws Exception {
        String id = taoNhap(congDan1, "TAM_VANG");
        Callable<Integer> nopMotLan = () -> nop(congDan1, id).andReturn().getResponse().getStatus();
        try (var luong = Executors.newFixedThreadPool(2)) {
            var lanMot = luong.submit(nopMotLan);
            var lanHai = luong.submit(nopMotLan);
            assertThat(List.of(lanMot.get(), lanHai.get())).containsExactlyInAnyOrder(200, 409);
        }
        xem(congDan1, id).andExpect(jsonPath("$.lichSu[*].thaoTac", contains("CREATE", "SUBMIT")));
    }

    @Test
    void UT_173_submit_dueDateSkipsHolidayFromDatabase() throws Exception {
        jdbc.update("""
                INSERT INTO NGAY_NGHI_LE (NGAY_NGHI, TEN_NGAY_NGHI, NGUOI_TAO, NGUOI_SUA)
                VALUES (?::date, 'Ngày nghỉ thử', gen_random_uuid(), gen_random_uuid())""", hanSau(1));
        try {
            nop(congDan1, taoNhap(congDan1, "TAM_VANG")).andExpect(status().isOk())
                    .andExpect(jsonPath("$.hanGiaiQuyet").value(hanSau(2)));
        } finally {
            jdbc.update("DELETE FROM NGAY_NGHI_LE");
        }
    }

    @Test
    void UT_174_submit_procedureNoLongerActive_returns404() throws Exception {
        String id = taoNhap(congDan1, "TAM_VANG");
        jdbc.update("UPDATE THU_TUC SET DANG_AP_DUNG = FALSE WHERE MA_THU_TUC = 'TAM_VANG'");
        try {
            nop(congDan1, id).andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.message").value("Không tìm thấy thủ tục."));
        } finally {
            jdbc.update("UPDATE THU_TUC SET DANG_AP_DUNG = TRUE WHERE MA_THU_TUC = 'TAM_VANG'");
        }
        xem(congDan1, id).andExpect(jsonPath("$.trangThai").value("DRAFT"));
    }

    @Test
    void UT_175_list_hugePageOrInvalidCode_returns400() throws Exception {
        lietKe(congDan1, "trang=2147483647&kichThuoc=100").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.trang").value("Trang không đúng định dạng."));
        mvc.perform(get("/api/ho-so").param("maHoSo", "a\0b").param("maThuTuc", "a\0b").header("Authorization", congDan1))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.maHoSo").value("Mã hồ sơ không đúng định dạng."))
                .andExpect(jsonPath("$.fields.maThuTuc").value("Mã thủ tục không đúng định dạng."));
        lietKe(congDan1, "trang=&kichThuoc=&trangThai=&maHoSo=&maThuTuc=").andExpect(status().isOk())
                .andExpect(jsonPath("$.trang").value(0)).andExpect(jsonPath("$.kichThuoc").value(20));
    }

    @Test
    void UT_176_submit_documentConfigWithoutRequiredFlag_isNotSkipped() throws Exception {
        String id = taoNhap(congDan1, "TAM_VANG");
        jdbc.update("""
                UPDATE THU_TUC SET GIAY_TO_YEU_CAU = '[{"maGiayTo":"A","tenGiayTo":"Giấy A"}]' WHERE MA_THU_TUC = 'TAM_VANG'""");
        try {
            nop(congDan1, id).andExpect(status().isInternalServerError());
        } finally {
            jdbc.update("UPDATE THU_TUC SET GIAY_TO_YEU_CAU = '[]' WHERE MA_THU_TUC = 'TAM_VANG'");
        }
        xem(congDan1, id).andExpect(jsonPath("$.trangThai").value("DRAFT"));
    }

    @Test
    void UT_058_detail_otherOwnerOrUnknown_returns404() throws Exception {
        for (String id : new String[] {taoNhap(congDan1, "TAM_TRU"), UUID.randomUUID().toString()}) {
            xem(congDan2, id).andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("MSG-E010"));
        }
    }

    /** Biểu mẫu chỉ có một trường "truongMoi", dùng để phân biệt phiên bản. */
    static final String BIEU_MAU_MOI = "{\"components\":[{\"type\":\"textfield\",\"key\":\"truongMoi\"}]}";

    int themPhienBanTamTru(String trangThai) {
        int phienBan = jdbc.queryForObject("""
                SELECT max(b.PHIEN_BAN) + 1 FROM BIEU_MAU_THU_TUC b JOIN THU_TUC t ON t.ID = b.ID_THU_TUC
                 WHERE t.MA_THU_TUC = 'TAM_TRU'""", Integer.class);
        if ("ACTIVE".equals(trangThai)) {
            jdbc.update("""
                    UPDATE BIEU_MAU_THU_TUC SET TRANG_THAI = 'ARCHIVED'
                     WHERE TRANG_THAI = 'ACTIVE' AND ID_THU_TUC = (SELECT ID FROM THU_TUC WHERE MA_THU_TUC = 'TAM_TRU')""");
        }
        jdbc.update("""
                INSERT INTO BIEU_MAU_THU_TUC (ID, ID_THU_TUC, PHIEN_BAN, TRANG_THAI, BIEU_MAU_JSON, NGUOI_TAO, NGUOI_SUA)
                SELECT gen_random_uuid(), ID, ?, ?, ?::jsonb, NGUOI_SUA, NGUOI_SUA FROM THU_TUC WHERE MA_THU_TUC = 'TAM_TRU'""",
                phienBan, trangThai, BIEU_MAU_MOI);
        if ("ACTIVE".equals(trangThai)) {
            jdbc.update("UPDATE THU_TUC SET PHIEN_BAN = ?, BIEU_MAU_JSON = ?::jsonb WHERE MA_THU_TUC = 'TAM_TRU'",
                    phienBan, BIEU_MAU_MOI);
        }
        return phienBan;
    }

    int phienBanDangApDung() {
        return jdbc.queryForObject("SELECT PHIEN_BAN FROM THU_TUC WHERE MA_THU_TUC = 'TAM_TRU'", Integer.class);
    }

    /** Trả TAM_TRU về phiên bản trước khi test thêm phiên bản. */
    void khoiPhucTamTru(int phienBan) {
        jdbc.update("DELETE FROM HO_SO");
        jdbc.update("""
                UPDATE THU_TUC t SET PHIEN_BAN = b.PHIEN_BAN, BIEU_MAU_JSON = b.BIEU_MAU_JSON
                  FROM BIEU_MAU_THU_TUC b WHERE b.ID_THU_TUC = t.ID AND b.PHIEN_BAN = ? AND t.MA_THU_TUC = 'TAM_TRU'""", phienBan);
        jdbc.update("""
                DELETE FROM BIEU_MAU_THU_TUC
                 WHERE PHIEN_BAN > ? AND ID_THU_TUC = (SELECT ID FROM THU_TUC WHERE MA_THU_TUC = 'TAM_TRU')""", phienBan);
        jdbc.update("""
                UPDATE BIEU_MAU_THU_TUC SET TRANG_THAI = 'ACTIVE'
                 WHERE PHIEN_BAN = ? AND ID_THU_TUC = (SELECT ID FROM THU_TUC WHERE MA_THU_TUC = 'TAM_TRU')""", phienBan);
    }

    @Test
    void UT_211_create_usesVersionSentByPage() throws Exception {
        int cu = phienBanDangApDung();
        try {
            int moi = themPhienBanTamTru("ACTIVE");
            for (var cap : new String[][] {{",\"phienBanBieuMau\":" + cu, "" + cu},
                    {",\"phienBanBieuMau\":" + moi, "" + moi}, {"", "" + moi}}) {
                JsonNode hoSo = docJson(tao(congDan1, "{\"maThuTuc\":\"TAM_TRU\"" + cap[0] + "}")
                        .andExpect(status().isCreated()));
                assertThat(hoSo.get("phienBanBieuMau").asInt()).isEqualTo(Integer.parseInt(cap[1]));
                assertThat(hoSo.get("bieuMau").toString().contains("truongMoi")).isEqualTo(cap[1].equals("" + moi));
                jdbc.update("DELETE FROM HO_SO WHERE ID = ?::uuid", hoSo.get("id").asString());
            }
        } finally {
            khoiPhucTamTru(cu);
        }
    }

    @Test
    void UT_212_create_draftOrUnknownVersion_returns400() throws Exception {
        int cu = phienBanDangApDung();
        try {
            int nhap = themPhienBanTamTru("DRAFT");
            Long truoc = jdbc.queryForObject("SELECT count(*) FROM HO_SO", Long.class);
            for (int phienBan : new int[] {nhap, 999, 0}) {
                tao(congDan1, "{\"maThuTuc\":\"TAM_TRU\",\"phienBanBieuMau\":" + phienBan + "}")
                        .andExpect(status().isBadRequest())
                        .andExpect(jsonPath("$.fields.phienBanBieuMau").value("Phiên bản biểu mẫu không đúng định dạng."));
            }
            assertThat(jdbc.queryForObject("SELECT count(*) FROM HO_SO", Long.class)).isEqualTo(truoc);
        } finally {
            khoiPhucTamTru(cu);
        }
    }

    @Test
    void UT_213_draft_keepsItsVersionAfterActivation() throws Exception {
        int cu = phienBanDangApDung();
        try {
            String id = taoNhap(congDan1, "TAM_TRU");
            int moi = themPhienBanTamTru("ACTIVE");
            JsonNode xem = docJson(mvc.perform(get("/api/ho-so/{id}", id).header("Authorization", congDan1))
                    .andExpect(status().isOk()));
            JsonNode luu = docJson(mvc.perform(put("/api/ho-so/{id}", id).header("Authorization", congDan1)
                    .contentType(MediaType.APPLICATION_JSON).content("{\"duLieuToKhai\":{}}"))
                    .andExpect(status().isOk()));
            for (JsonNode hoSo : new JsonNode[] {xem, luu}) {
                assertThat(hoSo.get("phienBanBieuMau").asInt()).isEqualTo(cu);
                assertThat(hoSo.get("bieuMau").toString()).doesNotContain("truongMoi");
            }
            jdbc.update("DELETE FROM HO_SO WHERE ID = ?::uuid", id);
            assertThat(docJson(tao(congDan1, "{\"maThuTuc\":\"TAM_TRU\"}")).get("phienBanBieuMau").asInt()).isEqualTo(moi);
        } finally {
            khoiPhucTamTru(cu);
        }
    }
}
