/** Kiểm thử tích hợp API hồ sơ phía cán bộ (UT-081..UT-090, UT-136, UT-137, UT-229, UT-231); kho lưu trữ được giả lập. */
package vn.tthc.officer.hoso;

import vn.tthc.officer.common.LuuTruS3Exception;
import vn.tthc.officer.tep.GioiHanTepInterceptor;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.CannotGetJdbcConnectionException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.CannotCreateTransactionException;
import vn.tthc.officer.config.TthcProperties;
import vn.tthc.officer.taikhoan.NguoiDungRepository;
import vn.tthc.officer.xacthuc.JwtService;
import vn.tthc.officer.tep.LuuTruS3Service;
import vn.tthc.officer.test.PostgresTestcontainer;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestcontainer.class)
@ActiveProfiles("test")
class HoSoApiTest {

    static final byte[] PDF = "%PDF-".getBytes();

    @Autowired MockMvc mvc;
    @Autowired tools.jackson.databind.json.JsonMapper json;
    @Autowired JdbcTemplate jdbc;
    @Autowired JwtService jwt;
    @Autowired NguoiDungRepository nguoiDungRepository;
    @Autowired GioiHanTepInterceptor gioiHanTep;
    @Autowired TthcProperties props;
    @MockitoBean LuuTruS3Service luuTru;

    UUID hanMuonNhat;
    UUID nopSau;
    UUID nopTruoc;
    UUID hoSoNhap;
    UUID daDuyet;

    @BeforeEach
    void chuanBi() {
        jdbc.update("DELETE FROM HO_SO");
        hanMuonNhat = themHoSo("SUBMITTED", "2026-12-15T01:00:00Z", "2026-12-20");
        nopSau = themHoSo("SUBMITTED", "2026-12-15T03:00:00Z", "2026-12-18");
        nopTruoc = themHoSo("SUBMITTED", "2026-12-15T02:00:00Z", "2026-12-18");
        hoSoNhap = themHoSo("DRAFT", null, null);
        daDuyet = themHoSo("APPROVED", "2026-12-14T01:00:00Z", "2026-12-17");
        jdbc.update("""
                UPDATE HO_SO SET GHI_CHU_CAN_BO = 'Đã kiểm tra',
                       ID_CAN_BO = (SELECT ID FROM NGUOI_DUNG WHERE TEN_DANG_NHAP = 'canbo1') WHERE ID = ?""", daDuyet);
    }

    UUID themHoSo(String trangThai, String ngayNop, String hanGiaiQuyet) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO HO_SO (ID, MA_HO_SO, ID_THU_TUC, ID_NGUOI_NOP, TRANG_THAI, DU_LIEU_TO_KHAI, PHIEN_BAN_BIEU_MAU,
                                   NGAY_NOP, HAN_GIAI_QUYET, NGUOI_TAO, NGUOI_SUA)
                SELECT ?, ?, t.ID, n.ID, ?, '{"hoTen": "Nguyễn Văn An"}', t.PHIEN_BAN, ?::timestamptz, ?::date, n.ID, n.ID
                  FROM THU_TUC t, NGUOI_DUNG n
                 WHERE t.MA_THU_TUC = 'TAM_TRU' AND n.SO_CCCD = '001090000001'
                """, id, ngayNop == null ? null : "HS-" + id.toString().substring(0, 8), trangThai, ngayNop, hanGiaiQuyet);
        themLichSu(id, "CREATE", "DRAFT", "2026-12-13T01:00:00Z");
        if (ngayNop != null) themLichSu(id, "SUBMIT", "SUBMITTED", ngayNop);
        return id;
    }

    void themLichSu(UUID idHoSo, String thaoTac, String trangThaiSau, String ngayTao) {
        jdbc.update("""
                INSERT INTO LICH_SU_HO_SO (ID, ID_HO_SO, ID_NGUOI_THUC_HIEN, THAO_TAC, TRANG_THAI_SAU, NGAY_TAO, NGUOI_TAO, NGUOI_SUA)
                SELECT ?, ID, ID_NGUOI_NOP, ?, ?, ?::timestamptz, ID_NGUOI_NOP, ID_NGUOI_NOP FROM HO_SO WHERE ID = ?
                """, UUID.randomUUID(), thaoTac, trangThaiSau, ngayTao, idHoSo);
    }

    UUID themTep(UUID idHoSo, String maGiayTo) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO TEP_HO_SO (ID, ID_HO_SO, MA_GIAY_TO, TEN_TEP, LOAI_TEP, DUNG_LUONG, KHOA_LUU_TRU, ID_NGUOI_TAI,
                                       NGUOI_TAO, NGUOI_SUA)
                SELECT ?, ID, ?, 'Tờ khai CT01.pdf', 'application/pdf', 5, 'applications/x.pdf', ID_NGUOI_NOP,
                       ID_NGUOI_NOP, ID_NGUOI_NOP FROM HO_SO WHERE ID = ?""", id, maGiayTo, idHoSo);
        return id;
    }

    String bearer(String tenDangNhap) {
        return "Bearer " + jwt.phatHanh(nguoiDungRepository.findByTenDangNhap(tenDangNhap).orElseThrow()).value();
    }

    ResultActions goi(String duongDan, Object... thamSo) throws Exception {
        return mvc.perform(get(duongDan, thamSo).header("Authorization", bearer("canbo1")));
    }

    @Test
    void UT_081_list_defaultsToSubmitted_orderedByDueDate() throws Exception {
        goi("/api/ho-so").andExpect(status().isOk())
                .andExpect(jsonPath("$.danhSach[*].id",
                        contains(nopTruoc.toString(), nopSau.toString(), hanMuonNhat.toString())))
                .andExpect(jsonPath("$.danhSach[0].hoTenNguoiNop").value("Nguyễn Văn An"))
                .andExpect(jsonPath("$.danhSach[0].soCccdNguoiNop").value("001090000001"))
                .andExpect(jsonPath("$.danhSach[0].tenThuTuc").value("Đăng ký tạm trú"))
                .andExpect(jsonPath("$.danhSach[0].hanGiaiQuyet").value("2026-12-18"));
    }

    @Test
    void UT_082_list_filtersAndPages() throws Exception {
        goi("/api/ho-so?trangThai=APPROVED&trang=0&kichThuoc=2").andExpect(status().isOk())
                .andExpect(jsonPath("$.danhSach", hasSize(1))).andExpect(jsonPath("$.tongSo").value(1));
        goi("/api/ho-so?trang=1&kichThuoc=2").andExpect(jsonPath("$.danhSach", hasSize(1)))
                .andExpect(jsonPath("$.tongSo").value(3)).andExpect(jsonPath("$.tongSoTrang").value(2));
    }

    @Test
    void list_filtersByProcedureAndKeyword() throws Exception {
        String maHoSo = jdbc.queryForObject("SELECT MA_HO_SO FROM HO_SO WHERE ID = ?", String.class, nopSau);
        timKiem("tuKhoa", " " + maHoSo.toLowerCase() + " ").andExpect(status().isOk())
                .andExpect(jsonPath("$.danhSach[*].id", contains(nopSau.toString()))).andExpect(jsonPath("$.tongSo").value(1));
        for (String tuKhoa : new String[] {"", "0010900000", "001090000001", "nguyễn văn", "NGUYỄN VĂN"}) {
            timKiem("maThuTuc", "TAM_TRU", "tuKhoa", tuKhoa).andExpect(jsonPath("$.tongSo").value(3));
        }
        for (String thamSo : new String[] {"maThuTuc", "tuKhoa"}) {
            for (String giaTri : new String[] {"%", "_", "'", "' OR 1=1 --", "') OR ('1'='1", "'; SELECT 1/0; --", ":trangThai", "$$?"}) {
                timKiem(thamSo, giaTri).andExpect(status().isOk()).andExpect(jsonPath("$.tongSo").value(0));
            }
            timKiem(thamSo, "a\u0000b").andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("MSG-E006"));
        }
        timKiem("trangThai", "ALL", "maThuTuc", "GPLX").andExpect(jsonPath("$.tongSo").value(0));
    }

    @Test
    void timKiem_bodyRongHoacSai_vaKhongDocTuKhoaTrenUrl() throws Exception {
        timKiem().andExpect(status().isOk()).andExpect(jsonPath("$.tongSo").value(3));
        timKiem("trangThai", "DRAFT", "trang", "-1", "kichThuoc", "101").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.trangThai").exists()).andExpect(jsonPath("$.fields.trang").exists())
                .andExpect(jsonPath("$.fields.kichThuoc").exists());
        goi("/api/ho-so?tuKhoa=khong-co-ai").andExpect(jsonPath("$.tongSo").value(3));
        mvc.perform(post("/api/ho-so/tim-kiem")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/ho-so/tim-kiem").header("Authorization", bearer("001090000001")))
                .andExpect(status().isForbidden());
    }

    /** capGiaTri: tên trường, giá trị, tên trường, giá trị... */
    ResultActions timKiem(String... capGiaTri) throws Exception {
        var body = new java.util.LinkedHashMap<String, String>();
        for (int i = 0; i < capGiaTri.length; i += 2) body.put(capGiaTri[i], capGiaTri[i + 1]);
        return mvc.perform(post("/api/ho-so/tim-kiem").header("Authorization", bearer("canbo1"))
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body)));
    }

    @Test
    void UT_083_list_invalidParams_returnsFieldErrors() throws Exception {
        goi("/api/ho-so?trangThai=DRAFT&trang=-1&kichThuoc=101").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MSG-E006"))
                .andExpect(jsonPath("$.fields.trangThai").value("Trạng thái không đúng định dạng."))
                .andExpect(jsonPath("$.fields.trang").exists())
                .andExpect(jsonPath("$.fields.kichThuoc").exists());
    }

    @Test
    void UT_084_UT_087_requiresOfficerToken() throws Exception {
        for (String duongDan : new String[] {"/api/ho-so", "/api/ho-so/" + nopTruoc}) {
            mvc.perform(get(duongDan)).andExpect(status().isUnauthorized());
            mvc.perform(get(duongDan).header("Authorization", bearer("001090000001"))).andExpect(status().isForbidden());
        }
    }

    @Test
    void UT_137_list_all_excludesDraft_andShowsAssignee() throws Exception {
        goi("/api/ho-so?trangThai=ALL").andExpect(status().isOk())
                .andExpect(jsonPath("$.tongSo").value(4))
                .andExpect(jsonPath("$.danhSach[0].id").value(daDuyet.toString()))
                .andExpect(jsonPath("$.danhSach[0].tenCanBoXuLy").value("Lê Văn Cường"))
                .andExpect(jsonPath("$.danhSach[1].tenCanBoXuLy", nullValue()));
    }

    @Test
    void UT_085_detail_returnsFormFilesAndHistory() throws Exception {
        themTep(nopTruoc, "CT01");
        themTep(nopTruoc, "CHO_O_HOP_PHAP");
        goi("/api/ho-so/{id}", nopTruoc).andExpect(status().isOk())
                .andExpect(jsonPath("$.trangThai").value("SUBMITTED"))
                .andExpect(jsonPath("$.duLieuToKhai.hoTen").value("Nguyễn Văn An"))
                .andExpect(jsonPath("$.bieuMau.components").isArray())
                .andExpect(jsonPath("$.giayToYeuCau", hasSize(3)))
                .andExpect(jsonPath("$.hoTenNguoiNop").value("Nguyễn Văn An"))
                .andExpect(jsonPath("$.soCccdNguoiNop").value("001090000001"))
                .andExpect(jsonPath("$.tepDinhKem", hasSize(2)))
                .andExpect(jsonPath("$.lichSu[*].thaoTac", contains("CREATE", "SUBMIT")))
                .andExpect(jsonPath("$.lichSu[0].tenNguoiThucHien").value("Nguyễn Văn An"))
                .andExpect(jsonPath("$.ghiChuCanBo", nullValue()));
    }

    @Test
    void UT_086_detail_unknownOrDraft_returns404() throws Exception {
        for (Object id : new Object[] {"abc", UUID.randomUUID(), hoSoNhap}) {
            goi("/api/ho-so/{id}", id).andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.message").value("Không tìm thấy hồ sơ."));
        }
    }

    @Test
    void UT_136_detail_showsAssigneeAndNote() throws Exception {
        goi("/api/ho-so/{id}", daDuyet).andExpect(status().isOk())
                .andExpect(jsonPath("$.idCanBoXuLy").value("d1b9f3d3-b7b9-4883-aa37-9a6aef14d0df"))
                .andExpect(jsonPath("$.tenCanBoXuLy").value("Lê Văn Cường"))
                .andExpect(jsonPath("$.ghiChuCanBo").value("Đã kiểm tra"));
    }

    @Test
    void UT_088_download_returnsBytesAndSafeHeaders() throws Exception {
        when(luuTru.doc("applications/x.pdf")).thenAnswer(goi -> new java.io.ByteArrayInputStream(PDF));
        goi("/api/ho-so/{id}/tep/{idTep}", nopTruoc, themTep(nopTruoc, "CT01")).andExpect(status().isOk())
                .andExpect(content().bytes(PDF))
                .andExpect(header().string("Content-Type", "application/pdf"))
                .andExpect(header().string("Content-Disposition",
                        containsString("filename*=UTF-8''T%E1%BB%9D%20khai%20CT01.pdf")))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"));
    }

    @Test
    void UT_089_download_otherApplicationOrDraft_returns404() throws Exception {
        Object[][] truongHop = {{nopSau, themTep(nopTruoc, "CT01")}, {hoSoNhap, themTep(hoSoNhap, "CT01")}, {nopTruoc, "x"}};
        for (Object[] t : truongHop) {
            goi("/api/ho-so/{id}/tep/{idTep}", t).andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.message").value("Không tìm thấy tệp đính kèm."));
        }
    }

    @Test
    void UT_090_download_storageFailure_returns503() throws Exception {
        when(luuTru.doc(anyString())).thenThrow(new LuuTruS3Exception("S3 down", null));
        goi("/api/ho-so/{id}/tep/{idTep}", nopTruoc, themTep(nopTruoc, "CT01"))
                .andExpect(status().isServiceUnavailable()).andExpect(jsonPath("$.code").value("MSG-E999"));
    }

    @Test
    void UT_229_noDatabaseConnection_returns503() throws Exception {
        UUID idTep = themTep(nopTruoc, "CT01");
        when(luuTru.doc(anyString())).thenThrow(new CannotCreateTransactionException("pool"),
                new CannotGetJdbcConnectionException("pool"));
        for (int i = 0; i < 2; i++) {
            goi("/api/ho-so/{id}/tep/{idTep}", nopTruoc, idTep)
                    .andExpect(status().isServiceUnavailable()).andExpect(jsonPath("$.code").value("MSG-E999"));
        }
    }

    @Test
    void UT_231_fileLimit_returns503WhenFullAndReleasesSlots() throws Exception {
        UUID idTep = themTep(nopTruoc, "CT01");
        when(luuTru.doc(anyString())).thenAnswer(goi -> new java.io.ByteArrayInputStream(PDF));
        var yeuCauKhac = new MockHttpServletRequest("GET", "/");
        int soLuotDaChiem = props.storage().maxConcurrentFiles() - 1;
        for (int i = 0; i < soLuotDaChiem; i++) gioiHanTep.preHandle(yeuCauKhac, null, null);
        try {
            // Chỉ còn 1 lượt: lần tải lỗi và lần tải thành công đều phải trả lại lượt.
            goi("/api/ho-so/{id}/tep/{idTep}", nopSau, idTep).andExpect(status().isNotFound());
            goi("/api/ho-so/{id}/tep/{idTep}", nopTruoc, idTep).andExpect(status().isOk());
            gioiHanTep.preHandle(yeuCauKhac, null, null);
            soLuotDaChiem++;
            goi("/api/ho-so/{id}/tep/{idTep}", nopTruoc, idTep).andExpect(status().isServiceUnavailable())
                    .andExpect(jsonPath("$.code").value("MSG-E999"));
        } finally {
            for (int i = 0; i < soLuotDaChiem; i++) gioiHanTep.afterCompletion(yeuCauKhac, null, null, null);
        }
        goi("/api/ho-so/{id}/tep/{idTep}", nopTruoc, idTep).andExpect(status().isOk());
    }

    @Test
    void UT_217_detail_usesFormOfApplicationVersion() throws Exception {
        var thuTuc = jdbc.queryForMap("SELECT ID, PHIEN_BAN, BIEU_MAU_JSON::text AS JSON FROM THU_TUC WHERE MA_THU_TUC = 'TAM_TRU'");
        jdbc.update("UPDATE THU_TUC SET PHIEN_BAN = ?, BIEU_MAU_JSON = '{\"components\":[]}' WHERE ID = ?",
                (Integer) thuTuc.get("phien_ban") + 1, thuTuc.get("id"));
        try {
            goi("/api/ho-so/{id}", nopTruoc).andExpect(status().isOk())
                    .andExpect(jsonPath("$.phienBanBieuMau").value(thuTuc.get("phien_ban")))
                    .andExpect(jsonPath("$.bieuMau.components[0].key").value("panelCoQuanThucHien"));
        } finally {
            jdbc.update("UPDATE THU_TUC SET PHIEN_BAN = ?, BIEU_MAU_JSON = ?::jsonb WHERE ID = ?",
                    thuTuc.get("phien_ban"), thuTuc.get("json"), thuTuc.get("id"));
        }
    }
}
