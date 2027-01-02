/** Kiểm thử tích hợp API-OFF-003 đối chiếu tờ khai với dữ liệu dân cư (F-OFF-013). */
package vn.tthc.officer.doichieu;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;
import vn.tthc.officer.taikhoan.NguoiDungRepository;
import vn.tthc.officer.test.PostgresTestcontainer;
import vn.tthc.officer.xacthuc.JwtService;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestcontainer.class)
@ActiveProfiles("test")
@ExtendWith(OutputCaptureExtension.class)
@Transactional // Hoàn tác mọi thay đổi dữ liệu mẫu sau từng test.
class DoiChieuHoSoApiTest {

    static final String DOI_CHIEU = "/api/ho-so/{id}/doi-chieu";
    static final String TAM_TRU_KHOP = """
            {"soDinhDanh": "001090000001", "hoTen": "nguyễn  văn an", "ngaySinh": "1990-05-20T00:00:00+07:00",
             "gioiTinh": "NAM", "sdtLienHe": "0912345601"}""";
    static final String NOI_THUONG_TRU = ", \"noiThuongTru\": \"số 12 ngõ 5 phố Đội Cấn Phường Ba Đình; Thành phố Hà Nội.\"}";

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired JwtService jwt;
    @Autowired NguoiDungRepository nguoiDungRepository;

    UUID themHoSo(String maThuTuc, String toKhai) {
        return themHoSo("SUBMITTED", maThuTuc, toKhai);
    }

    UUID themHoSo(String trangThai, String maThuTuc, String toKhai) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO HO_SO (ID, MA_HO_SO, ID_THU_TUC, ID_NGUOI_NOP, TRANG_THAI, DU_LIEU_TO_KHAI, PHIEN_BAN_BIEU_MAU,
                                   NGUOI_TAO, NGUOI_SUA)
                SELECT ?, ?, t.ID, n.ID, ?, ?::jsonb, t.PHIEN_BAN, n.ID, n.ID
                  FROM THU_TUC t, NGUOI_DUNG n
                 WHERE t.MA_THU_TUC = ? AND n.SO_CCCD = '001090000001'
                """, id, "DRAFT".equals(trangThai) ? null : "HS-" + id.toString().substring(0, 8), trangThai, toKhai, maThuTuc);
        return id;
    }

    String bearer(String tenDangNhap) {
        return "Bearer " + jwt.phatHanh(nguoiDungRepository.findByTenDangNhap(tenDangNhap).orElseThrow()).value();
    }

    ResultActions doiChieu(Object id) throws Exception {
        return mvc.perform(get(DOI_CHIEU, id).header("Authorization", bearer("canbo1")));
    }

    static String muc(String khoa, String truong) {
        return "$.mucDoiChieu[?(@.khoa == '" + khoa + "')]." + truong;
    }

    @Test
    void matchingDeclaration_ignoresCaseAndDateFormat_andReportsMissingRegistryValue() throws Exception {
        UUID id = themHoSo("TAM_TRU", TAM_TRU_KHOP.replace("}", ", \"email\": \"an@example.vn\"" + NOI_THUONG_TRU));
        doiChieu(id).andExpect(status().isOk())
                .andExpect(jsonPath("$.idHoSo").value(id.toString()))
                .andExpect(jsonPath("$.coAnhXa").value(true))
                .andExpect(jsonPath("$.danhSachDoiTuong[0].maDoiTuong").value("NGUOI_DE_NGHI"))
                .andExpect(jsonPath("$.danhSachDoiTuong[0].soCccd").value("001090000001"))
                .andExpect(jsonPath("$.danhSachDoiTuong[0].coDuLieu").value(true))
                .andExpect(jsonPath("$.tongHop.khop").value(6))
                .andExpect(jsonPath("$.tongHop.lech").value(0))
                .andExpect(jsonPath("$.tongHop.khongCoDuLieu").value(1))
                .andExpect(jsonPath(muc("noiThuongTru", "ketQua"), contains("MATCH")))
                .andExpect(jsonPath(muc("email", "ketQua"), contains("NOT_FOUND")))
                .andExpect(jsonPath(muc("ngaySinh", "giaTriKhai"), contains("20/05/1990")))
                .andExpect(jsonPath(muc("ngaySinh", "giaTriDanCu"), contains("20/05/1990")))
                .andExpect(jsonPath("$.khopThongTinCoBan").value(true))
                .andExpect(jsonPath("$.truongLech", empty()));
    }

    @Test
    void comparesWithLatestRegistryData_andReportsMismatchAndEmpty() throws Exception {
        UUID id = themHoSo("TAM_TRU", """
                {"soDinhDanh": "001090000001", "hoTen": "Nguyễn Văn An", "ngaySinh": "31/02", "sdtLienHe": "0900000000",
                 "noiThuongTru": "Số 1 Hoàng Hoa Thám"}""");
        jdbc.update("UPDATE CONG_DAN SET HO_TEN = 'Nguyễn Văn Ân' WHERE SO_CCCD = '001090000001'");
        doiChieu(id).andExpect(status().isOk())
                .andExpect(jsonPath(muc("hoTen", "ketQua"), contains("MISMATCH")))
                .andExpect(jsonPath(muc("hoTen", "giaTriDanCu"), contains("Nguyễn Văn Ân")))
                .andExpect(jsonPath(muc("ngaySinh", "ketQua"), contains("MISMATCH")))
                .andExpect(jsonPath(muc("noiThuongTru", "ketQua"), contains("MISMATCH")))
                .andExpect(jsonPath(muc("gioiTinh", "ketQua"), contains("EMPTY")))
                .andExpect(jsonPath(muc("gioiTinh", "giaTriKhai"), contains(nullValue())))
                .andExpect(jsonPath("$.khopThongTinCoBan").value(false))
                .andExpect(jsonPath("$.truongLech", contains("Họ và tên")));
    }

    @Test
    void residenceFields_followConditionAndHouseholdType() throws Exception {
        UUID id = themHoSo("TAM_VANG", """
                {"soDdcn": "001090000002", "hoTen": "Trần Thị Bình", "loaiNoiCuTru": "TAM_TRU", "tinhCuTru": 1, "xaCuTru": 8}""");
        doiChieu(id).andExpect(status().isOk())
                .andExpect(jsonPath(muc("tinhCuTru", "ketQua"), contains("MATCH")))
                .andExpect(jsonPath(muc("xaCuTru", "ketQua"), contains("MATCH")))
                .andExpect(jsonPath(muc("xaCuTru", "giaTriKhai"), contains("8 – Phường Ngọc Hà")))
                .andExpect(jsonPath(muc("diaChiCuTru", "ketQua"), contains("EMPTY")))
                .andExpect(jsonPath("$.khopThongTinCoBan").value(true));
    }

    @Test
    void householdMissing_fallsBackToRegistryAddress() throws Exception {
        UUID id = themHoSo("TAM_VANG", """
                {"soDdcn": "001080000009", "loaiNoiCuTru": "THUONG_TRU", "xaCuTru": 8, "diaChiCuTru": "số 1 hoàng hoa thám"}""");
        doiChieu(id).andExpect(status().isOk())
                .andExpect(jsonPath(muc("xaCuTru", "ketQua"), contains("MISMATCH")))
                .andExpect(jsonPath(muc("xaCuTru", "giaTriDanCu"), contains("4 – Phường Ba Đình")))
                .andExpect(jsonPath(muc("diaChiCuTru", "ketQua"), contains("MATCH")));
    }

    @Test
    void addressText_ignoresPunctuation() throws Exception {
        UUID id = themHoSo("GPLX", """
                {"soCccd": "001090000001", "noiThuongTru": "số 12 ngõ 5 phố Đội Cấn Phường Ba Đình; Thành phố Hà Nội."}""");
        doiChieu(id).andExpect(status().isOk())
                .andExpect(jsonPath(muc("noiThuongTru", "ketQua"), contains("MATCH")));
    }

    @Test
    void thuongTru_comparesMatchAndMismatch() throws Exception {
        UUID khop = themHoSo("THUONG_TRU", TAM_TRU_KHOP);
        doiChieu(khop).andExpect(status().isOk())
                .andExpect(jsonPath("$.coAnhXa").value(true))
                .andExpect(jsonPath("$.tongHop.khop").value(5))
                .andExpect(jsonPath("$.tongHop.lech").value(0))
                .andExpect(jsonPath("$.khopThongTinCoBan").value(true))
                .andExpect(jsonPath("$.truongLech", empty()));

        UUID lech = themHoSo("THUONG_TRU", TAM_TRU_KHOP.replace("nguyễn  văn an", "Người Khác"));
        doiChieu(lech).andExpect(status().isOk())
                .andExpect(jsonPath(muc("hoTen", "ketQua"), contains("MISMATCH")))
                .andExpect(jsonPath("$.khopThongTinCoBan").value(false))
                .andExpect(jsonPath("$.truongLech", contains("Họ và tên")));
    }

    @Test
    void unknownCitizen_allFieldsNotFound() throws Exception {
        UUID id = themHoSo("TAM_TRU", "{\"soDinhDanh\": \"099999999999\", \"hoTen\": \"Ai Đó\"}");
        doiChieu(id).andExpect(status().isOk())
                .andExpect(jsonPath("$.danhSachDoiTuong[0].coDuLieu").value(false))
                .andExpect(jsonPath(muc("hoTen", "ketQua"), contains("NOT_FOUND")))
                .andExpect(jsonPath("$.mucDoiChieu[?(@.ketQua != 'EMPTY')].ketQua", everyItem(is("NOT_FOUND"))))
                .andExpect(jsonPath("$.truongLech", contains("Số CCCD (không tồn tại trong dữ liệu dân cư)")));
    }

    @Test
    void impossibleDates_areMismatch_notServerError_andViewIsAudited() throws Exception {
        for (String ngay : new String[] {"1990-02-30", "31/02/1990"}) {
            UUID id = themHoSo("TAM_TRU", TAM_TRU_KHOP.replace("1990-05-20T00:00:00+07:00", ngay));
            doiChieu(id).andExpect(status().isOk()).andExpect(jsonPath(muc("ngaySinh", "ketQua"), contains("MISMATCH")));
        }
        UUID id = themHoSo("TAM_TRU", TAM_TRU_KHOP.replace("+07:00", ""));
        doiChieu(id).andExpect(jsonPath(muc("ngaySinh", "ketQua"), contains("MATCH")));
    }

    @Test
    void procedureWithoutMapping_isNotApplicable() throws Exception {
        UUID id = themHoSo("TAM_TRU", TAM_TRU_KHOP);
        jdbc.update("UPDATE THU_TUC SET ANH_XA_DIEN_SAN = NULL WHERE MA_THU_TUC = 'TAM_TRU'");
        doiChieu(id).andExpect(status().isOk())
                .andExpect(jsonPath("$.coAnhXa").value(false))
                .andExpect(jsonPath("$.mucDoiChieu", empty()))
                .andExpect(jsonPath("$.khopThongTinCoBan").value(true));
    }

    @Test
    void unsupportedMapping_returns500_insteadOfSkippingChecks() throws Exception {
        UUID id = themHoSo("TAM_TRU", TAM_TRU_KHOP);
        jdbc.update("""
                UPDATE THU_TUC SET ANH_XA_DIEN_SAN = '{"subjects":[{"name":"A","idKey":"soDinhDanh",
                    "fields":[{"key":"hoTen","type":"HEAD"}]}]}'::jsonb WHERE MA_THU_TUC = 'TAM_TRU'""");
        doiChieu(id).andExpect(status().isInternalServerError()).andExpect(jsonPath("$.code").value("MSG-E999"));
    }

    @Test
    void unknownDraftOrInvalidId_returns404() throws Exception {
        for (Object id : new Object[] {themHoSo("DRAFT", "TAM_TRU", "{}"), UUID.randomUUID(), "abc"}) {
            doiChieu(id).andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("MSG-E010"))
                    .andExpect(jsonPath("$.message").value("Không tìm thấy hồ sơ."));
        }
    }

    @Test
    void requiresOfficerToken() throws Exception {
        UUID id = themHoSo("TAM_TRU", TAM_TRU_KHOP);
        mvc.perform(get(DOI_CHIEU, id)).andExpect(status().isUnauthorized());
        mvc.perform(get(DOI_CHIEU, id).header("Authorization", bearer("001090000001"))).andExpect(status().isForbidden());
    }

    @Test
    void log_hasCountsButNoPersonalData(CapturedOutput output) throws Exception {
        doiChieu(themHoSo("TAM_TRU", TAM_TRU_KHOP)).andExpect(status().isOk());
        assertThat(output).contains("application.verification")
                .doesNotContain("001090000001", "Nguyễn Văn An", "nguyễn  văn an", "0912345601");
    }
}
