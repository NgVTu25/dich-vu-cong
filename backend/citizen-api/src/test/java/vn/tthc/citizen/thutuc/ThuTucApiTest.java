/* DD-API-CIT-014, DD-API-CIT-015 – danh mục và chi tiết thủ tục trên PostgreSQL thật (UT-155..UT-161). */
package vn.tthc.citizen.thutuc;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;
import vn.tthc.citizen.config.TthcProperties;
import vn.tthc.citizen.taikhoan.NguoiDungRepository;
import vn.tthc.citizen.xacthuc.JwtService;
import vn.tthc.citizen.test.PostgresTestcontainer;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestcontainer.class)
@ActiveProfiles("test")
class ThuTucApiTest {

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired TthcProperties props;
    @Autowired NguoiDungRepository users;

    ResultActions danhSach() throws Exception { return mvc.perform(get("/api/thu-tuc")); }

    ResultActions chiTiet(String maThuTuc) throws Exception { return mvc.perform(get("/api/thu-tuc/{maThuTuc}", maThuTuc)); }

    @Test
    void UT_155_list_withoutToken_returnsActiveProceduresOnly_withoutForm() throws Exception {
        danhSach()
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].maThuTuc", contains("GPLX", "TAM_TRU", "TAM_VANG", "THUONG_TRU")))
                .andExpect(jsonPath("$[*].bieuMau").doesNotExist())
                .andExpect(jsonPath("$[*].canCuPhapLy").doesNotExist())
                .andExpect(jsonPath("$[*].moTa").doesNotExist());
    }

    @Test
    void UT_156_list_returnsGuidanceOfEachProcedure() throws Exception {
        danhSach()
                .andExpect(jsonPath("$[0].tenThuTuc").value("Cấp đổi, cấp lại giấy phép lái xe"))
                .andExpect(jsonPath("$[0].maQuocGia").value("1.115978"))
                .andExpect(jsonPath("$[0].soNgayXuLy").value(1))
                .andExpect(jsonPath("$[0].lePhi").value("115.000đ"))
                .andExpect(jsonPath("$[0].giayToYeuCau", hasSize(6)))
                .andExpect(jsonPath("$[1].tenThuTuc").value("Đăng ký tạm trú"))
                .andExpect(jsonPath("$[1].maQuocGia").value("1.116789"))
                .andExpect(jsonPath("$[1].linhVuc").value("Đăng ký, quản lý cư trú"))
                .andExpect(jsonPath("$[1].coQuanGiaiQuyet").value("Công an cấp xã nơi đăng ký tạm trú"))
                .andExpect(jsonPath("$[1].soNgayXuLy").value(3))
                .andExpect(jsonPath("$[1].lePhi").value("7.000đ"))
                .andExpect(jsonPath("$[1].giayToYeuCau", hasSize(3)))
                .andExpect(jsonPath("$[2].maQuocGia").value("1.003677"))
                .andExpect(jsonPath("$[2].soNgayXuLy").value(1))
                .andExpect(jsonPath("$[2].lePhi").value("Miễn lệ phí"))
                .andExpect(jsonPath("$[2].giayToYeuCau", hasSize(0)))
                .andExpect(jsonPath("$[3].tenThuTuc").value("Đăng ký thường trú"))
                .andExpect(jsonPath("$[3].maQuocGia").value("1.116788"))
                .andExpect(jsonPath("$[3].coQuanGiaiQuyet").value("Công an cấp xã nơi đăng ký thường trú"))
                .andExpect(jsonPath("$[3].soNgayXuLy").value(7))
                .andExpect(jsonPath("$[3].lePhi").value("10.000đ"))
                .andExpect(jsonPath("$[3].giayToYeuCau", hasSize(4)));
    }

    @Test
    @Transactional
    void UT_157_list_noActiveProcedure_returnsEmptyArray() throws Exception {
        jdbc.update("UPDATE THU_TUC SET DANG_AP_DUNG = FALSE");
        danhSach().andExpect(status().isOk()).andExpect(content().json("[]"));
    }

    @Test
    void UT_158_detail_withoutToken_returnsGuidanceAndForm() throws Exception {
        chiTiet("TAM_TRU")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.maThuTuc").value("TAM_TRU"))
                .andExpect(jsonPath("$.maQuocGia").value("1.116789"))
                .andExpect(jsonPath("$.choLuuNhap").value(false))
                .andExpect(jsonPath("$.giayToYeuCau[*].maGiayTo", contains("CT01", "CHO_O_HOP_PHAP", "QUAN_HE_NHAN_THAN")))
                .andExpect(jsonPath("$.giayToYeuCau[*].batBuoc", contains(true, false, false)))
                .andExpect(jsonPath("$.bieuMau.components[0].key").value("panelCoQuanThucHien"))
                .andExpect(jsonPath("$.canCuPhapLy", containsString("Thông tư 116/2026/TT-BCA")))
                .andExpect(jsonPath("$.moTa", notNullValue()))
                .andExpect(jsonPath("$.id").doesNotExist())
                .andExpect(jsonPath("$.phienBan").doesNotExist())
                .andExpect(jsonPath("$.anhXaDienSan").doesNotExist());
    }

    @Test
    void UT_159_detail_returnsDocumentRulesAsStored() throws Exception {
        chiTiet("GPLX")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.maQuocGia").value("1.115978"))
                .andExpect(jsonPath("$.choLuuNhap").value(true))
                .andExpect(jsonPath("$.soNgayXuLy").value(1))
                .andExpect(jsonPath("$.lePhi").value("115.000đ"))
                .andExpect(jsonPath("$.canCuPhapLy", containsString("Thông tư 108/2026/TT-BCA")))
                .andExpect(jsonPath("$.giayToYeuCau[*].maGiayTo", contains("GKSK_CHUNG_THUC_DIEN_TU", "HO_CHIEU",
                        "GIAY_TO_DOI_CHIEU", "ANH_CHAN_DUNG_3X4", "GIAY_PHEP_LAI_XE", "CAN_CUOC_CONG_DAN")))
                .andExpect(jsonPath("$.giayToYeuCau[*].batBuoc", everyItem(is(false))))
                .andExpect(jsonPath("$.giayToYeuCau[0].ghiChu").value("Bắt buộc nếu không tra cứu bằng mã GKSK điện tử"))
                .andExpect(jsonPath("$.giayToYeuCau[3].loaiTep", contains("jpg", "jpeg", "png")))
                .andExpect(jsonPath("$.giayToYeuCau[3].dungLuongToiDaKb").value(700));
        chiTiet("TAM_VANG")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.maQuocGia").value("1.003677"))
                .andExpect(jsonPath("$.giayToYeuCau", hasSize(0)));
        chiTiet("THUONG_TRU")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tenThuTuc").value("Đăng ký thường trú"))
                .andExpect(jsonPath("$.maQuocGia").value("1.116788"))
                .andExpect(jsonPath("$.soNgayXuLy").value(7))
                .andExpect(jsonPath("$.giayToYeuCau", hasSize(4)))
                .andExpect(jsonPath("$.giayToYeuCau[*].maGiayTo",
                        contains("CT01", "CHO_O_HOP_PHAP", "QUAN_HE_NHAN_THAN", "XAC_NHAN_DIEN_TICH")))
                .andExpect(jsonPath("$.giayToYeuCau[0].batBuoc").value(true))
                .andExpect(jsonPath("$.bieuMau.components[0].key").value("panelCoQuanThucHien"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"KHONG_CO", "tam_tru"})
    void UT_160_detail_unknown_returns404(String maThuTuc) throws Exception {
        chiTiet(maThuTuc)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("MSG-E010"))
                .andExpect(jsonPath("$.message").value("Không tìm thấy thủ tục."));
    }

    @Test
    @Transactional
    void UT_160_detail_inactive_returns404() throws Exception {
        jdbc.update("UPDATE THU_TUC SET DANG_AP_DUNG = FALSE WHERE MA_THU_TUC = 'THUONG_TRU'");
        chiTiet("THUONG_TRU")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("MSG-E010"))
                .andExpect(jsonPath("$.message").value("Không tìm thấy thủ tục."));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/thu-tuc", "/api/thu-tuc/TAM_TRU"})
    void UT_161_tokenIsStillCheckedWhenSent(String duongDan) throws Exception {
        var khoaKhac = new TthcProperties.Jwt("another-secret-0123456789-abcdefghij", props.jwt().issuer(), 60, 60);
        mvc.perform(get(duongDan).header("Authorization", bearer(props.jwt()))).andExpect(status().isOk());
        mvc.perform(get(duongDan).header("Authorization", bearer(khoaKhac))).andExpect(status().isUnauthorized());
    }

    private String bearer(TthcProperties.Jwt cauHinh) {
        return "Bearer " + new JwtService(new TthcProperties(cauHinh, null, null))
                .phatHanh(users.findByTenDangNhap("001090000001").orElseThrow()).value();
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
    void UT_218_detail_returnsVersionOfActiveForm() throws Exception {
        int cu = phienBanDangApDung();
        try {
            chiTiet("TAM_TRU").andExpect(jsonPath("$.phienBanBieuMau").value(cu));
            int moi = themPhienBanTamTru("ACTIVE");
            chiTiet("TAM_TRU").andExpect(jsonPath("$.phienBanBieuMau").value(moi))
                    .andExpect(jsonPath("$.bieuMau.components[0].key").value("truongMoi"));
            danhSach().andExpect(jsonPath("$[*].phienBanBieuMau").doesNotExist());
        } finally {
            khoiPhucTamTru(cu);
        }
    }
}
