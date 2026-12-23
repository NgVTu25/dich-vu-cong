/** Kiểm thử tích hợp API duyệt tài khoản người dân trên officer-api (API-OFF-005, 006, 007, 011). */
package vn.tthc.officer.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import vn.tthc.officer.repo.NguoiDungRepository;
import vn.tthc.officer.security.JwtService;
import vn.tthc.officer.test.PostgresTestcontainer;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestcontainer.class)
@ActiveProfiles("test")
class TaiKhoanCongDanApiTest {

    static final String CCCD_CO_DU_LIEU_DAN_CU = "079199200001";
    static final String NGUOI_DUNG_HE_THONG = "251443e3-c1c9-439a-9581-b21f6bfdaf10";
    static final String HO_GIA_DINH_002 = "22222222-2222-4222-8222-000000000002";
    static final String HO_TAM_TRU_001 = "22222222-2222-4222-8222-000000000003";

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;
    @Autowired JwtService jwt;
    @Autowired NguoiDungRepository nguoiDungRepository;
    @Autowired PlatformTransactionManager quanLyGiaoDich;

    String tokenCanBo;

    @BeforeEach
    void chuanBi() throws Exception {
        xoaDuLieuThu();
        tokenCanBo = layTokenCanBo();
    }

    @AfterEach
    void donDep() {
        xoaDuLieuThu();
    }

    void xoaDuLieuThu() {
        jdbc.update("DELETE FROM NGUOI_DUNG WHERE VAI_TRO = 'CITIZEN' "
                + "AND TEN_DANG_NHAP NOT IN ('001090000001', '001090000002')");
        jdbc.update("DELETE FROM THANH_VIEN_HO WHERE SO_CCCD LIKE '0791992%'");
        jdbc.update("DELETE FROM CONG_DAN WHERE SO_CCCD LIKE '0791992%'");
    }

    String layTokenCanBo() throws Exception {
        String phanHoi = mvc.perform(post("/api/xac-thuc/dang-nhap").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tenDangNhap\":\"canbo1\",\"matKhau\":\"Canbo@123\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return "Bearer " + json.readTree(phanHoi).get("token").asString();
    }

    String layTokenCongDan() {
        return "Bearer " + jwt.phatHanh(nguoiDungRepository.findByTenDangNhap("001090000001").orElseThrow()).value();
    }

    UUID taoTaiKhoanCongDan(String soCccd, String hoTen, String trangThai, Instant ngayTao) {
        return taoTaiKhoanCongDan(soCccd, soCccd, hoTen, trangThai, ngayTao);
    }

    UUID taoTaiKhoanCongDan(String tenDangNhap, String soCccd, String hoTen, String trangThai, Instant ngayTao) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO NGUOI_DUNG (ID, TEN_DANG_NHAP, MAT_KHAU_BAM, HO_TEN, VAI_TRO, SO_CCCD, EMAIL, SO_DIEN_THOAI,
                                        MA_TINH, TEN_TINH, MA_XA, TEN_XA, DIA_CHI_CHI_TIET,
                                        NGAY_TAO, NGUOI_TAO, NGAY_SUA, NGUOI_SUA, TRANG_THAI)
                VALUES (?, ?, '$2a$10$Z0PsTisNQNcm5q8aqauMve8i3W1xeYiwGzYLzuCBHbOwgMBVOvGbu', ?, 'CITIZEN', ?, ?,
                        '0912345678', 1, 'Thành phố Hà Nội', 8, 'Phường Ngọc Hà', 'Số 7 phố Đội Cấn', ?, ?, ?, ?, ?)""",
                id, tenDangNhap, hoTen, soCccd, tenDangNhap + "@example.com",
                Timestamp.from(ngayTao), id, Timestamp.from(ngayTao), id, trangThai);
        return id;
    }

    void themDuLieuDanCu() {
        jdbc.update("""
                INSERT INTO CONG_DAN (SO_CCCD, HO_TEN, NGAY_SINH, GIOI_TINH, SO_DIEN_THOAI, MA_TINH_HIEN_TAI,
                    TEN_TINH_HIEN_TAI, MA_XA_HIEN_TAI, TEN_XA_HIEN_TAI, DIA_CHI_HIEN_TAI,
                    EMAIL, NGUOI_TAO, NGUOI_SUA)
                VALUES (?, 'Trần Thị Bình', '1994-11-02', 'NU', '0999999999', 1, 'Thành phố Hà Nội', 8, 'Phường Ngọc Hà',
                        'Số 7 phố Đội Cấn', 'khac@example.com', ?, ?)""",
                CCCD_CO_DU_LIEU_DAN_CU, UUID.fromString(NGUOI_DUNG_HE_THONG), UUID.fromString(NGUOI_DUNG_HE_THONG));
        jdbc.update("""
                INSERT INTO THANH_VIEN_HO (ID, ID_HO_GIA_DINH, SO_CCCD, QUAN_HE_VOI_CHU_HO, NGAY_VAO_HO,
                    DANG_CU_TRU, NGUOI_TAO, NGUOI_SUA)
                VALUES (gen_random_uuid(), ?, ?, 'CON', '2020-01-01', TRUE, ?, ?)""",
                UUID.fromString(HO_GIA_DINH_002), CCCD_CO_DU_LIEU_DAN_CU, UUID.fromString(NGUOI_DUNG_HE_THONG), UUID.fromString(NGUOI_DUNG_HE_THONG));
    }

    void themDuLieuDanCuKhop(String soCccd, String hoTen, String soDienThoai) {
        jdbc.update("""
                INSERT INTO CONG_DAN (SO_CCCD, HO_TEN, NGAY_SINH, GIOI_TINH, SO_DIEN_THOAI,
                    NGUOI_TAO, NGUOI_SUA)
                VALUES (?, ?, '1994-11-02', 'NU', ?, ?, ?)""",
                soCccd, hoTen, soDienThoai, UUID.fromString(NGUOI_DUNG_HE_THONG), UUID.fromString(NGUOI_DUNG_HE_THONG));
    }

    JsonNode layJson(String url, Object... thamSo) throws Exception {
        return json.readTree(mvc.perform(get(url, thamSo).header("Authorization", tokenCanBo))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
    }

    ResultActions guiXetDuyet(Object id, String noiDung) throws Exception {
        return mvc.perform(post("/api/tai-khoan-cong-dan/{id}/xet-duyet", id).header("Authorization", tokenCanBo)
                .contentType(MediaType.APPLICATION_JSON).content(noiDung));
    }

    static List<String> layHoTen(JsonNode danhSach) {
        List<String> hoTen = new ArrayList<>();
        danhSach.forEach(dong -> hoTen.add(dong.get("hoTen").asString()));
        return hoTen;
    }

    @Test
    void UT_096_danhSachChoDuyet_cuNhatTruoc() throws Exception {
        themDuLieuDanCu();
        UUID taiKhoanA = taoTaiKhoanCongDan(CCCD_CO_DU_LIEU_DAN_CU, "Người A", "PENDING",
                Instant.parse("2026-12-16T01:00:00Z"));
        UUID taiKhoanB = taoTaiKhoanCongDan("079199200002", "Người B", "PENDING",
                Instant.parse("2026-12-16T02:00:00Z"));
        JsonNode danhSach = layJson("/api/tai-khoan-cong-dan").get("danhSach");
        assertThat(danhSach).hasSize(2);
        assertThat(danhSach.get(0).get("id").asString()).isEqualTo(taiKhoanA.toString());
        assertThat(danhSach.get(1).get("id").asString()).isEqualTo(taiKhoanB.toString());
        assertThat(danhSach.get(0).get("coDuLieuDanCu").asBoolean()).isTrue();
        assertThat(danhSach.get(1).get("coDuLieuDanCu").asBoolean()).isFalse();
    }

    @Test
    void UT_097_locTaiKhoanDaDuyet() throws Exception {
        JsonNode ketQua = json.readTree(mvc.perform(get("/api/tai-khoan-cong-dan").header("Authorization", tokenCanBo)
                .param("trangThai", "ACTIVE")).andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertThat(layHoTen(ketQua.get("danhSach"))).contains("Nguyễn Văn An", "Trần Thị Bình")
                .doesNotContain("Lê Văn Cường");
    }

    @Test
    void UT_098_thamSoSai_traVe400_khongToken_traVe401() throws Exception {
        mvc.perform(get("/api/tai-khoan-cong-dan").header("Authorization", tokenCanBo)
                        .param("trangThai", "X").param("kichThuoc", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MSG-E006"))
                .andExpect(jsonPath("$.fields.trangThai").exists())
                .andExpect(jsonPath("$.fields.kichThuoc").exists());
        mvc.perform(get("/api/tai-khoan-cong-dan")).andExpect(status().isUnauthorized());
    }

    @Test
    void UT_099_chiTiet_coDuLieuDanCu_doiChieuTungTruong() throws Exception {
        themDuLieuDanCu();
        UUID id = taoTaiKhoanCongDan(CCCD_CO_DU_LIEU_DAN_CU, "Trần Thị Bình", "PENDING", Instant.now());
        JsonNode ketQua = layJson("/api/tai-khoan-cong-dan/{id}", id);
        assertThat(ketQua.get("taiKhoan").get("trangThai").asString()).isEqualTo("PENDING");
        JsonNode danCu = ketQua.get("duLieuDanCu");
        assertThat(danCu.get("hoTen").asString()).isEqualTo("Trần Thị Bình");
        assertThat(danCu.get("hoTenChuHo").asString()).isEqualTo("Trần Văn Bảo");
        assertThat(danCu.get("quanHeVoiChuHo").asString()).isEqualTo("CON");
        List<String> cacTruong = new ArrayList<>();
        List<String> cacKetQua = new ArrayList<>();
        ketQua.get("mucDoiChieu").forEach(i -> {
            cacTruong.add(i.get("khoa").asString());
            cacKetQua.add(i.get("ketQua").asString());
        });
        assertThat(cacTruong).containsExactly("hoTen", "soDienThoai", "email", "maTinh", "maXa", "diaChiChiTiet");
        assertThat(cacKetQua).containsExactly("MATCH", "MISMATCH", "MISMATCH", "MATCH", "MATCH", "MATCH");
        assertThat(ketQua.get("mucDoiChieu").get(4).get("giaTriDanCu").asString()).isEqualTo("8 – Phường Ngọc Hà");
    }

    @Test
    void UT_100_chiTiet_khongCoDuLieuDanCu() throws Exception {
        UUID id = taoTaiKhoanCongDan("079199200003", "Người C", "PENDING", Instant.now());
        JsonNode ketQua = layJson("/api/tai-khoan-cong-dan/{id}", id);
        assertThat(ketQua.get("duLieuDanCu").isNull()).isTrue();
        ketQua.get("mucDoiChieu").forEach(i -> assertThat(i.get("ketQua").asString()).isEqualTo("NOT_FOUND"));
    }

    @Test
    void UT_101_chiTiet_khongTimThay() throws Exception {
        String maCanBo = jdbc.queryForObject("SELECT ID::text FROM NGUOI_DUNG WHERE TEN_DANG_NHAP = 'canbo1'", String.class);
        for (String id : new String[] {"abc", maCanBo, UUID.randomUUID().toString()}) {
            mvc.perform(get("/api/tai-khoan-cong-dan/{id}", id).header("Authorization", tokenCanBo))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("MSG-E010"))
                    .andExpect(jsonPath("$.message").value("Không tìm thấy tài khoản."));
        }
    }

    @Test
    void UT_102_pheDuyet() throws Exception {
        themDuLieuDanCuKhop("079199200004", "Người D", "0912345678");
        UUID id = taoTaiKhoanCongDan("079199200004", "Người D", "PENDING", Instant.now());
        guiXetDuyet(id, "{\"quyetDinh\":\"APPROVE\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.taiKhoan.trangThai").value("ACTIVE"))
                .andExpect(jsonPath("$.taiKhoan.tenNguoiDuyet").value("Lê Văn Cường"))
                .andExpect(jsonPath("$.taiKhoan.ngayDuyet").isNotEmpty());
    }

    @Test
    void UT_103_tuChoi_catKhoangTrangLyDo() throws Exception {
        UUID id = taoTaiKhoanCongDan("079199200005", "Người E", "PENDING", Instant.now());
        guiXetDuyet(id, "{\"quyetDinh\":\"REJECT\",\"ghiChu\":\" Sai số CCCD \"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.taiKhoan.trangThai").value("REJECTED"))
                .andExpect(jsonPath("$.taiKhoan.ghiChuDuyet").value("Sai số CCCD"));
    }

    @Test
    void UT_104_duLieuXetDuyetSai_traVe400() throws Exception {
        UUID id = taoTaiKhoanCongDan("079199200006", "Người F", "PENDING", Instant.now());
        guiXetDuyet(id, "{}").andExpect(status().isBadRequest()).andExpect(jsonPath("$.fields.quyetDinh").exists());
        guiXetDuyet(id, "{\"quyetDinh\":\"X\"}").andExpect(status().isBadRequest()).andExpect(jsonPath("$.fields.quyetDinh").exists());
        guiXetDuyet(id, "{\"quyetDinh\":\"REJECT\"}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MSG-E006"))
                .andExpect(jsonPath("$.fields.ghiChu").value("Vui lòng nhập Lý do từ chối."));
        guiXetDuyet(id, "{\"quyetDinh\":\"REJECT\",\"ghiChu\":\"\\u2003\"}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.ghiChu").value("Vui lòng nhập Lý do từ chối."));
        guiXetDuyet(id, "{\"quyetDinh\":\"REJECT\",\"ghiChu\":\"" + "a".repeat(501) + "\"}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.ghiChu").value("Lý do không được vượt quá 500 ký tự."));
        guiXetDuyet(id, "{malformed").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MSG-E006"));
        mvc.perform(post("/api/tai-khoan-cong-dan/{id}/xet-duyet", id).header("Authorization", tokenCanBo)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MSG-E006"));
        String trangThai = jdbc.queryForObject("SELECT TRANG_THAI FROM NGUOI_DUNG WHERE ID = ?", String.class, id);
        assertThat(trangThai).isEqualTo("PENDING");
    }

    @Test
    void UT_105_daXuLy_traVe409_khongTimThay_traVe404() throws Exception {
        UUID id = taoTaiKhoanCongDan("079199200007", "Người G", "ACTIVE", Instant.now());
        guiXetDuyet(id, "{\"quyetDinh\":\"APPROVE\"}").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MSG-E019"))
                .andExpect(jsonPath("$.message").value("Tài khoản không ở trạng thái chờ duyệt."));
        guiXetDuyet(id, "{\"quyetDinh\":\"REJECT\",\"ghiChu\":\"Trễ\"}").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MSG-E019"));
        assertThat(jdbc.queryForObject("SELECT TRANG_THAI FROM NGUOI_DUNG WHERE ID = ?", String.class, id))
                .isEqualTo("ACTIVE");
        String maCanBo = jdbc.queryForObject("SELECT ID::text FROM NGUOI_DUNG WHERE TEN_DANG_NHAP = 'canbo1'", String.class);
        guiXetDuyet(maCanBo, "{\"quyetDinh\":\"APPROVE\"}").andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("MSG-E010"));
        guiXetDuyet(UUID.randomUUID(), "{\"quyetDinh\":\"APPROVE\"}").andExpect(status().isNotFound());
    }

    @Test
    void haiCanBoXuLyCungLuc_nguoiSauNhan409() throws Exception {
        UUID id = taoTaiKhoanCongDan("079199200015", "Người K", "PENDING", Instant.now());
        CompletableFuture<Integer> nguoiSau = new TransactionTemplate(quanLyGiaoDich).execute(giaoDich -> {
            jdbc.update("UPDATE NGUOI_DUNG SET TRANG_THAI = 'ACTIVE' WHERE ID = ?", id);
            CompletableFuture<Integer> yeuCau = CompletableFuture.supplyAsync(() -> {
                try {
                    return guiXetDuyet(id, "{\"quyetDinh\":\"REJECT\",\"ghiChu\":\"Trễ\"}").andReturn().getResponse().getStatus();
                } catch (Exception e) {
                    throw new CompletionException(e);
                }
            });
            // Người sau đã đọc thấy PENDING và đang chờ khóa dòng thì người trước mới commit.
            await().until(() -> jdbc.queryForObject("SELECT count(*) FROM pg_locks WHERE NOT granted", Integer.class) > 0);
            return yeuCau;
        });
        assertThat(nguoiSau.get(10, TimeUnit.SECONDS)).isEqualTo(409);
        assertThat(jdbc.queryForObject("SELECT TRANG_THAI FROM NGUOI_DUNG WHERE ID = ?", String.class, id))
                .isEqualTo("ACTIVE");
    }

    @Test
    void UT_141_khongPheDuyet_khiThieuHoacLechDuLieuDanCu() throws Exception {
        UUID thieuDanCu = taoTaiKhoanCongDan("079199200008", "Không Tồn Tại", "PENDING", Instant.now());
        guiXetDuyet(thieuDanCu, "{\"quyetDinh\":\"APPROVE\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MSG-E021"));

        themDuLieuDanCu();
        UUID lechDanCu = taoTaiKhoanCongDan(CCCD_CO_DU_LIEU_DAN_CU, "Trần Thị Sai", "PENDING", Instant.now());
        guiXetDuyet(lechDanCu, "{\"quyetDinh\":\"APPROVE\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MSG-E021"))
                .andExpect(jsonPath("$.message").value(
                        "Không thể phê duyệt do thông tin cơ bản không khớp dữ liệu dân cư: Họ và tên, Số điện thoại."));

        assertThat(jdbc.queryForObject("SELECT TRANG_THAI FROM NGUOI_DUNG WHERE ID = ?", String.class, lechDanCu))
                .isEqualTo("PENDING");
    }

    @Test
    void UT_142_tuDongTuChoi_taiKhoanKhongKhop() throws Exception {
        themDuLieuDanCuKhop("079199200004", "Người Khớp", "0912345678");
        themDuLieuDanCu();
        UUID khop = taoTaiKhoanCongDan("079199200004", "Người Khớp", "PENDING", Instant.now());
        UUID lechSoDienThoai = taoTaiKhoanCongDan(CCCD_CO_DU_LIEU_DAN_CU, "Trần Thị Bình", "PENDING", Instant.now());
        UUID thieuDanCu = taoTaiKhoanCongDan("079199200009", "Chưa Có", "PENDING", Instant.now());
        UUID daDuyet = taoTaiKhoanCongDan("079199200010", "Đã Duyệt", "ACTIVE", Instant.now());

        JsonNode ketQua = json.readTree(mvc.perform(post("/api/tai-khoan-cong-dan/tu-dong-tu-choi")
                        .header("Authorization", tokenCanBo))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());

        assertThat(ketQua.get("soDaKiemTra").asInt()).isEqualTo(3);
        assertThat(ketQua.get("soBiTuChoi").asInt()).isEqualTo(2);
        List<String> cccdBiTuChoi = new ArrayList<>();
        ketQua.get("soCccdBiTuChoi").forEach(n -> cccdBiTuChoi.add(n.asString()));
        assertThat(cccdBiTuChoi).containsExactlyInAnyOrder(CCCD_CO_DU_LIEU_DAN_CU, "079199200009");

        assertThat(jdbc.queryForObject("SELECT TRANG_THAI FROM NGUOI_DUNG WHERE ID = ?", String.class, khop))
                .isEqualTo("PENDING");
        assertThat(jdbc.queryForObject("SELECT TRANG_THAI FROM NGUOI_DUNG WHERE ID = ?", String.class, daDuyet))
                .isEqualTo("ACTIVE");

        JsonNode chiTietLech = layJson("/api/tai-khoan-cong-dan/{id}", lechSoDienThoai);
        assertThat(chiTietLech.get("taiKhoan").get("trangThai").asString()).isEqualTo("REJECTED");
        assertThat(chiTietLech.get("taiKhoan").get("tenNguoiDuyet").asString()).isEqualTo("Lê Văn Cường");
        assertThat(chiTietLech.get("taiKhoan").get("ghiChuDuyet").asString()).contains("Số điện thoại");
    }

    @Test
    void UT_143_chiTiet_baoKetQuaKhopThongTinCoBan() throws Exception {
        themDuLieuDanCuKhop("079199200004", "Người D", "0912345678");
        UUID maKhop = taoTaiKhoanCongDan("079199200004", "Người D", "PENDING", Instant.now());
        JsonNode ketQuaKhop = layJson("/api/tai-khoan-cong-dan/{id}", maKhop);
        assertThat(ketQuaKhop.get("khopThongTinCoBan").asBoolean()).isTrue();
        assertThat(ketQuaKhop.get("truongLech")).isEmpty();

        themDuLieuDanCu();
        UUID maLech = taoTaiKhoanCongDan(CCCD_CO_DU_LIEU_DAN_CU, "Trần Thị Bình", "PENDING", Instant.now());
        JsonNode ketQuaLech = layJson("/api/tai-khoan-cong-dan/{id}", maLech);
        assertThat(ketQuaLech.get("khopThongTinCoBan").asBoolean()).isFalse();
        assertThat(ketQuaLech.get("truongLech").get(0).asString()).isEqualTo("Số điện thoại");
    }

    @Test
    void chiTiet_khopCaHaiKieuDatDau() throws Exception {
        themDuLieuDanCuKhop("079199200013", "Nguyễn Thị Hòa", "0912345678");
        UUID id = taoTaiKhoanCongDan("079199200013", "NGUYỄN THỊ HOÀ", "PENDING", Instant.now());
        assertThat(layJson("/api/tai-khoan-cong-dan/{id}", id).get("khopThongTinCoBan").asBoolean()).isTrue();

        themDuLieuDanCuKhop("079199200014", "Nguyễn Thị Hoa", "0912345678");
        UUID maKhacDau = taoTaiKhoanCongDan("079199200014", "Nguyễn Thị Hoà", "PENDING", Instant.now());
        assertThat(layJson("/api/tai-khoan-cong-dan/{id}", maKhacDau).get("khopThongTinCoBan").asBoolean()).isFalse();
    }

    @Test
    void chiTiet_dauCachKhongNgat_vanKhop() throws Exception {
        themDuLieuDanCuKhop("079199200016", "Nguyễn Văn Khánh", "0912345678");
        UUID id = taoTaiKhoanCongDan("079199200016", "Nguyễn\u00a0Văn Khánh", "PENDING", Instant.now());
        assertThat(layJson("/api/tai-khoan-cong-dan/{id}", id).get("khopThongTinCoBan").asBoolean()).isTrue();
    }

    @Test
    void chiTiet_khongCoCccd_khongKhop() throws Exception {
        UUID id = taoTaiKhoanCongDan("no-cccd-user", null, "Không Có CCCD", "PENDING", Instant.now());
        JsonNode ketQua = layJson("/api/tai-khoan-cong-dan/{id}", id);
        assertThat(ketQua.get("duLieuDanCu").isNull()).isTrue();
        assertThat(ketQua.get("khopThongTinCoBan").asBoolean()).isFalse();
        ketQua.get("mucDoiChieu").forEach(i -> assertThat(i.get("ketQua").asString()).isEqualTo("NOT_FOUND"));
    }

    @Test
    void chiTiet_chiCoHoTamTru_khongTraThongTinHo() throws Exception {
        String cccdTamTru = "079199200011";
        themDuLieuDanCuKhop(cccdTamTru, "Người Tạm Trú", "0912345678");
        jdbc.update("""
                INSERT INTO THANH_VIEN_HO (ID, ID_HO_GIA_DINH, SO_CCCD, QUAN_HE_VOI_CHU_HO, NGAY_VAO_HO,
                    DANG_CU_TRU, NGUOI_TAO, NGUOI_SUA)
                VALUES (gen_random_uuid(), ?, ?, 'CON', '2024-01-01', TRUE, ?, ?)""",
                UUID.fromString(HO_TAM_TRU_001), cccdTamTru, UUID.fromString(NGUOI_DUNG_HE_THONG), UUID.fromString(NGUOI_DUNG_HE_THONG));
        UUID id = taoTaiKhoanCongDan(cccdTamTru, "Người Tạm Trú", "PENDING", Instant.now());

        JsonNode ketQua = layJson("/api/tai-khoan-cong-dan/{id}", id);
        JsonNode danCu = ketQua.get("duLieuDanCu");
        assertThat(danCu.isNull()).isFalse();
        assertThat(danCu.get("soCccd").asString()).isEqualTo(cccdTamTru);
        assertThat(danCu.get("soCccdChuHo").isNull()).isTrue();
        assertThat(danCu.get("hoTenChuHo").isNull()).isTrue();
        assertThat(danCu.get("quanHeVoiChuHo").isNull()).isTrue();
    }

    @Test
    void tokenCongDan_moiApi_traVe403() throws Exception {
        String tokenCongDan = layTokenCongDan();
        UUID id = taoTaiKhoanCongDan("079199200012", "Người H", "PENDING", Instant.now());

        mvc.perform(get("/api/tai-khoan-cong-dan").header("Authorization", tokenCongDan))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/tai-khoan-cong-dan/{id}", id).header("Authorization", tokenCongDan))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/tai-khoan-cong-dan/{id}/xet-duyet", id).header("Authorization", tokenCongDan)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"quyetDinh\":\"APPROVE\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/tai-khoan-cong-dan/tu-dong-tu-choi").header("Authorization", tokenCongDan))
                .andExpect(status().isForbidden());
    }
}
