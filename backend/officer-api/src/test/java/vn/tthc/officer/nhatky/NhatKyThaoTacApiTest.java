/** Kiểm thử tích hợp ghi nhật ký thao tác trên officer-api (F-CM-007). */
package vn.tthc.officer.nhatky;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.ObjectMapper;
import vn.tthc.officer.tep.LuuTruS3Service;
import vn.tthc.officer.test.PostgresTestcontainer;
import vn.tthc.officer.xacthuc.KhoaNoiBoFilter;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestcontainer.class)
@ActiveProfiles("test")
class NhatKyThaoTacApiTest {

    static final String HE_THONG = "251443e3-c1c9-439a-9581-b21f6bfdaf10";

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;
    @Autowired PlatformTransactionManager quanLyGiaoDich;
    @Value("${tthc.security.internal-key}") String khoaNoiBo;
    @MockitoSpyBean NhatKyThaoTacService nhatKy;
    @MockitoBean LuuTruS3Service luuTru;

    String token;
    UUID canBo;

    @BeforeEach
    void chuanBi() throws Exception {
        xoaDuLieuThu();
        canBo = jdbc.queryForObject("SELECT ID FROM NGUOI_DUNG WHERE TEN_DANG_NHAP = 'canbo1'", UUID.class);
        Timestamp batDau = Timestamp.from(Instant.now().minusMillis(1));
        String phanHoi = dangNhap("canbo1", "Canbo@123").andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        token = "Bearer " + json.readTree(phanHoi).get("token").asString();
        // Hàng chờ ghi theo thứ tự: có dòng của lần đăng nhập này thì dòng của ca trước đã ghi hết, xóa được.
        await().atMost(Duration.ofSeconds(12)).until(() -> jdbc.queryForObject(
                "SELECT count(*) FROM NHAT_KY_THAO_TAC WHERE THOI_DIEM >= ?", Integer.class, batDau) > 0);
        jdbc.update("DELETE FROM NHAT_KY_THAO_TAC");
    }

    @AfterEach
    void xoaDuLieuThu() {
        jdbc.update("DELETE FROM TEP_HO_SO WHERE TEN_TEP = 'nhat-ky.pdf'");
        jdbc.update("DELETE FROM LICH_SU_HO_SO WHERE ID_HO_SO IN (SELECT ID FROM HO_SO WHERE MA_HO_SO LIKE 'HS-NK-%')");
        jdbc.update("DELETE FROM HO_SO WHERE MA_HO_SO LIKE 'HS-NK-%'");
        jdbc.update("DELETE FROM NGUOI_DUNG WHERE TEN_DANG_NHAP LIKE '0791993%' OR TEN_DANG_NHAP = 'canbo-nk'");
        jdbc.update("DELETE FROM CONG_DAN WHERE SO_CCCD LIKE '0791993%'");
    }

    ResultActions dangNhap(String ten, String matKhau) throws Exception {
        return mvc.perform(post("/api/xac-thuc/dang-nhap").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("tenDangNhap", ten, "matKhau", matKhau))));
    }

    List<Map<String, Object>> dongNhatKy() {
        return jdbc.queryForList("SELECT * FROM NHAT_KY_THAO_TAC ORDER BY THOI_DIEM, ID");
    }

    List<Map<String, Object>> choDu(int soDong) {
        await().atMost(Duration.ofSeconds(12)).until(() -> dongNhatKy().size() >= soDong);
        return dongNhatKy();
    }

    UUID taoTaiKhoan(String soCccd, boolean coDanCu) {
        if (coDanCu) {
            jdbc.update("""
                    INSERT INTO CONG_DAN (SO_CCCD, HO_TEN, NGAY_SINH, GIOI_TINH, SO_DIEN_THOAI, NGUOI_TAO, NGUOI_SUA)
                    VALUES (?, 'Người Nhật Ký', '1994-11-02', 'NU', '0912345678', ?::uuid, ?::uuid)""",
                    soCccd, HE_THONG, HE_THONG);
        }
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO NGUOI_DUNG (ID, TEN_DANG_NHAP, MAT_KHAU_BAM, HO_TEN, VAI_TRO, SO_CCCD, EMAIL, SO_DIEN_THOAI,
                                        NGUOI_TAO, NGUOI_SUA, TRANG_THAI)
                VALUES (?, ?, '$2a$10$Z0PsTisNQNcm5q8aqauMve8i3W1xeYiwGzYLzuCBHbOwgMBVOvGbu', 'Người Nhật Ký', 'CITIZEN',
                        ?, ?, '0912345678', ?, ?, 'PENDING')""",
                id, soCccd, soCccd, soCccd + "@example.com", id, id);
        return id;
    }

    ResultActions xetDuyet(UUID id, String noiDung) throws Exception {
        return mvc.perform(post("/api/tai-khoan-cong-dan/{id}/xet-duyet", id).header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).content(noiDung));
    }

    @Test
    void UT_241_xetDuyet_ghiMotDongMoiLan() throws Exception {
        UUID duyet = taoTaiKhoan("079199300001", true);
        UUID tuChoi = taoTaiKhoan("079199300002", true);

        xetDuyet(duyet, "{\"quyetDinh\":\"APPROVE\"}").andExpect(status().isOk());
        xetDuyet(tuChoi, "{\"quyetDinh\":\"REJECT\",\"ghiChu\":\"Sai ảnh\"}").andExpect(status().isOk());

        // ghiNgay: dòng có ngay khi request xong, không cần chờ.
        assertThat(dongNhatKy()).extracting(d -> d.get("thao_tac"), d -> d.get("id_nguoi_thuc_hien"),
                        d -> d.get("loai_doi_tuong"), d -> d.get("id_doi_tuong"), d -> d.get("chi_tiet"))
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("ACCOUNT_APPROVE", canBo, "ACCOUNT", duyet, null),
                        org.assertj.core.groups.Tuple.tuple("ACCOUNT_REJECT", canBo, "ACCOUNT", tuChoi, null));
    }

    @Test
    void UT_242_tuDongTuChoi_moiTaiKhoanMotDong() throws Exception {
        taoTaiKhoan("079199300003", true);
        UUID lech1 = taoTaiKhoan("079199300004", false);
        UUID lech2 = taoTaiKhoan("079199300005", false);

        for (int lan = 0; lan < 2; lan++) {
            mvc.perform(post("/api/tai-khoan-cong-dan/tu-dong-tu-choi").header("Authorization", token))
                    .andExpect(status().isOk());
            assertThat(dongNhatKy()).extracting(d -> d.get("thao_tac")).containsOnly("ACCOUNT_AUTO_REJECT");
            assertThat(dongNhatKy()).extracting(d -> d.get("id_doi_tuong")).containsExactlyInAnyOrder(lech1, lech2);
            assertThat(dongNhatKy()).extracting(d -> d.get("id_nguoi_thuc_hien")).containsOnly(canBo);
        }
    }

    @Test
    void UT_243_ghiNhatKyLoi_rollbackXetDuyet() throws Exception {
        UUID id = taoTaiKhoan("079199300006", true);
        // Stub trong giao dịch vì lời gọi stub vẫn đi qua proxy MANDATORY.
        new TransactionTemplate(quanLyGiaoDich).executeWithoutResult(s ->
                doThrow(new DataAccessResourceFailureException("loi-bi-mat")).when(nhatKy).ghiNgay(any()));

        xetDuyet(id, "{\"quyetDinh\":\"APPROVE\"}").andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("MSG-E999"));

        assertThat(jdbc.queryForObject("SELECT TRANG_THAI FROM NGUOI_DUNG WHERE ID = ?", String.class, id))
                .isEqualTo("PENDING");
        assertThat(dongNhatKy()).isEmpty();
    }

    @Test
    void UT_244_dangNhap_ghiKetQuaKhongGhiDuLieuNhap() throws Exception {
        UUID congDan = jdbc.queryForObject(
                "SELECT ID FROM NGUOI_DUNG WHERE TEN_DANG_NHAP = '001090000001'", UUID.class);
        UUID biChan = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO NGUOI_DUNG (ID, TEN_DANG_NHAP, MAT_KHAU_BAM, HO_TEN, VAI_TRO, EMAIL, DON_VI,
                                        NGUOI_TAO, NGUOI_SUA, TRANG_THAI)
                SELECT ?, 'canbo-nk', MAT_KHAU_BAM, HO_TEN, VAI_TRO, 'canbo-nk@example.com', DON_VI,
                       NGUOI_TAO, NGUOI_SUA, 'PENDING' FROM NGUOI_DUNG WHERE ID = ?""", biChan, canBo);

        dangNhap("canbo1", "Canbo@123").andExpect(status().isOk());
        dangNhap("canbo1", "matkhau-go-nham").andExpect(status().isUnauthorized());
        dangNhap("khong-ton-tai", "matkhau-go-nham").andExpect(status().isUnauthorized());
        dangNhap("001090000001", "Congdan@123").andExpect(status().isForbidden());
        dangNhap("canbo-nk", "Canbo@123").andExpect(status().isForbidden());
        dangNhap("canbo1", "").andExpect(status().isBadRequest());

        List<Map<String, Object>> dong = choDu(5);
        assertThat(dong).extracting(d -> d.get("thao_tac"), d -> d.get("id_nguoi_thuc_hien"),
                        d -> d.get("id_doi_tuong"), d -> d.get("chi_tiet"))
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("LOGIN_SUCCESS", canBo, canBo, null),
                        org.assertj.core.groups.Tuple.tuple("LOGIN_FAILED", null, canBo, null),
                        org.assertj.core.groups.Tuple.tuple("LOGIN_FAILED", null, null, null),
                        org.assertj.core.groups.Tuple.tuple("LOGIN_BLOCKED", null, congDan, "WRONG_ROLE"),
                        org.assertj.core.groups.Tuple.tuple("LOGIN_BLOCKED", null, biChan, "PENDING"));
        assertThat(dong.toString()).doesNotContain("matkhau-go-nham", "001090000001", "canbo1", "khong-ton-tai");
    }

    @Test
    void UT_245_canBoXem_ghiKhiThanhCong() throws Exception {
        UUID hoSo = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO HO_SO (ID, MA_HO_SO, ID_THU_TUC, ID_NGUOI_NOP, TRANG_THAI, DU_LIEU_TO_KHAI,
                                   PHIEN_BAN_BIEU_MAU, NGAY_NOP, HAN_GIAI_QUYET, NGUOI_TAO, NGUOI_SUA)
                SELECT ?, 'HS-NK-1', t.ID, u.ID, 'SUBMITTED', '{}'::jsonb, t.PHIEN_BAN, now(), now()::date + 3, u.ID, u.ID
                  FROM THU_TUC t, NGUOI_DUNG u WHERE t.MA_THU_TUC = 'TAM_TRU' AND u.TEN_DANG_NHAP = '001090000001'""", hoSo);
        UUID tep = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO TEP_HO_SO (ID, ID_HO_SO, MA_GIAY_TO, TEN_TEP, LOAI_TEP, DUNG_LUONG, KHOA_LUU_TRU,
                                       ID_NGUOI_TAI, NGUOI_TAO, NGUOI_SUA)
                SELECT ?, ID, 'CT01', 'nhat-ky.pdf', 'application/pdf', 1, 'k', ID_NGUOI_NOP, ID_NGUOI_NOP, ID_NGUOI_NOP
                  FROM HO_SO WHERE ID = ?""", tep, hoSo);
        UUID taiKhoan = taoTaiKhoan("079199300007", false);
        when(luuTru.doc(anyString())).thenAnswer(goi -> new java.io.ByteArrayInputStream(new byte[] {1}));

        mvc.perform(get("/api/ho-so").header("Authorization", token)).andExpect(status().isOk());
        mvc.perform(get("/api/ho-so/{id}", UUID.randomUUID()).header("Authorization", token)).andExpect(status().isNotFound());
        mvc.perform(post("/api/ho-so/{id}/tiep-nhan", hoSo).header("Authorization", token)).andExpect(status().isOk());
        mvc.perform(get("/api/ho-so/{id}", hoSo).header("Authorization", token)).andExpect(status().isOk());
        mvc.perform(get("/api/tai-khoan-cong-dan/{id}", taiKhoan).header("Authorization", token)).andExpect(status().isOk());
        mvc.perform(get("/api/ho-so/{id}/tep/{idTep}", hoSo, tep).header("Authorization", token)).andExpect(status().isOk());

        assertThat(choDu(4)).extracting(d -> d.get("thao_tac"), d -> d.get("id_nguoi_thuc_hien"),
                        d -> d.get("loai_doi_tuong"), d -> d.get("id_doi_tuong"), d -> d.get("chi_tiet"))
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("APPLICATION_LIST", canBo, null, null, null),
                        org.assertj.core.groups.Tuple.tuple("APPLICATION_VIEW", canBo, "APPLICATION", hoSo, null),
                        org.assertj.core.groups.Tuple.tuple("ACCOUNT_VIEW", canBo, "ACCOUNT", taiKhoan, null),
                        org.assertj.core.groups.Tuple.tuple("DOCUMENT_DOWNLOAD", canBo, "APPLICATION", hoSo, tep.toString()));
    }

    @Test
    void xemDanhSach_ghiKhongKemTuKhoa_loiThiKhongGhi() throws Exception {
        mvc.perform(get("/api/ho-so?trang=-1").header("Authorization", token)).andExpect(status().isBadRequest());
        mvc.perform(get("/api/tai-khoan-cong-dan?trang=-1").header("Authorization", token)).andExpect(status().isBadRequest());
        mvc.perform(post("/api/ho-so/tim-kiem").header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                .content("{\"tuKhoa\":\"001090000001\"}")).andExpect(status().isOk());
        mvc.perform(get("/api/tai-khoan-cong-dan").header("Authorization", token)).andExpect(status().isOk());

        assertThat(choDu(2)).extracting(d -> d.get("thao_tac"), d -> d.get("id_nguoi_thuc_hien"),
                        d -> d.get("loai_doi_tuong"), d -> d.get("id_doi_tuong"), d -> d.get("chi_tiet"))
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("APPLICATION_LIST", canBo, null, null, "tuKhoa"),
                        org.assertj.core.groups.Tuple.tuple("ACCOUNT_LIST", canBo, null, null, null));
    }

    /** Cán bộ đã đăng nhập: IP lấy từ header chỉ khi request có khóa nội bộ, ngược lại lấy IP kết nối. */
    @Test
    void diaChiIp_chiTinHeaderCuaMayChuWeb() throws Exception {
        for (String khoa : new String[] {khoaNoiBo, "khoa-sai"}) {
            mvc.perform(get("/api/ho-so").header("Authorization", token).header(KhoaNoiBoFilter.HEADER, khoa)
                    .header(KhoaNoiBoFilter.HEADER_IP, "203.0.113.7")).andExpect(status().isOk());
        }
        assertThat(choDu(2)).extracting(d -> d.get("dia_chi_ip")).containsExactly("203.0.113.7", "127.0.0.1");
    }

    @Test
    void UT_251_ghiNgayNgoaiGiaoDich_baoLoi() {
        var dong = DongNhatKy.veTaiKhoan(ThaoTac.ACCOUNT_APPROVE, canBo, canBo, null);
        assertThatThrownBy(() -> nhatKy.ghiNgay(List.of(dong))).isInstanceOf(IllegalTransactionStateException.class);
        assertThat(dongNhatKy()).isEmpty();
    }
}
