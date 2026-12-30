/** Kiểm thử tích hợp API xử lý hồ sơ của cán bộ (UT-125..UT-135, UT-138, UT-139, UT-187). */
package vn.tthc.officer.hoso;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.DynamicTest.dynamicTest;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;
import org.springframework.core.io.ClassPathResource;
import tools.jackson.databind.JsonNode;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.TimeUnit;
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
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.ObjectMapper;
import vn.tthc.officer.taikhoan.NguoiDungRepository;
import vn.tthc.officer.xacthuc.JwtService;
import vn.tthc.officer.test.PostgresTestcontainer;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestcontainer.class)
@ActiveProfiles("test")
class HoSoXuLyApiTest {

    static final String TIEP_NHAN = "/api/ho-so/{id}/tiep-nhan";
    static final String QUYET_DINH = "/api/ho-so/{id}/quyet-dinh";
    static final String TO_KHAI_KHOP = """
            {"soDinhDanh": "001090000001", "hoTen": "Nguyễn Văn An", "sdtLienHe": "0912345601"}""";

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired JwtService jwt;
    @Autowired TransactionTemplate giaoDich;
    @Autowired ObjectMapper json;
    @Autowired NguoiDungRepository nguoiDungRepository;

    @BeforeEach
    void chuanBi() {
        jdbc.update("DELETE FROM HO_SO");
    }

    UUID themHoSo(String trangThai) {
        return themHoSo(trangThai, "TAM_TRU", TO_KHAI_KHOP);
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

    ResultActions tiepNhan(String tenDangNhap, Object id) throws Exception {
        return mvc.perform(post(TIEP_NHAN, id).header("Authorization", bearer(tenDangNhap)));
    }

    ResultActions quyetDinh(String tenDangNhap, Object id, String quyetDinh, String ghiChu) throws Exception {
        Map<String, String> yeuCau = new HashMap<>();
        yeuCau.put("quyetDinh", quyetDinh);
        yeuCau.put("ghiChu", ghiChu);
        return mvc.perform(post(QUYET_DINH, id).header("Authorization", bearer(tenDangNhap))
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(yeuCau)));
    }

    void kiemTraChuaXuLy(UUID id) {
        assertThat(jdbc.queryForObject("SELECT TRANG_THAI FROM HO_SO WHERE ID = ?", String.class, id)).isEqualTo("IN_REVIEW");
        assertThat(demLichSu(id)).isZero();
    }

    int demLichSu(UUID idHoSo) {
        return jdbc.queryForObject("SELECT count(*) FROM LICH_SU_HO_SO WHERE ID_HO_SO = ?", Integer.class, idHoSo);
    }

    @Test
    void UT_125_receive_assignsOfficerAndWritesHistory() throws Exception {
        UUID id = themHoSo("SUBMITTED");
        tiepNhan("canbo1", id).andExpect(status().isOk())
                .andExpect(jsonPath("$.trangThai").value("IN_REVIEW"))
                .andExpect(jsonPath("$.tenCanBoXuLy").value("Lê Văn Cường"))
                .andExpect(jsonPath("$.lichSu[*].thaoTac", contains("RECEIVE")))
                .andExpect(jsonPath("$.lichSu[0].trangThaiTruoc").value("SUBMITTED"))
                .andExpect(jsonPath("$.lichSu[0].trangThaiSau").value("IN_REVIEW"))
                .andExpect(jsonPath("$.lichSu[0].tenNguoiThucHien").value("Lê Văn Cường"))
                .andExpect(jsonPath("$.lichSu[0].ghiChu", nullValue()));
        assertThat(jdbc.queryForObject("SELECT NGUOI_SUA = ID_CAN_BO FROM HO_SO WHERE ID = ?", Boolean.class, id)).isTrue();
    }

    @Test
    void UT_126_receive_wrongStatus_returns409_andKeepsFirstOfficer() throws Exception {
        UUID daTiepNhan = themHoSo("SUBMITTED");
        tiepNhan("canbo1", daTiepNhan).andExpect(status().isOk());
        for (UUID id : new UUID[] {daTiepNhan, themHoSo("APPROVED")}) {
            tiepNhan("admin", id).andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("MSG-E011"))
                    .andExpect(jsonPath("$.message").value("Hồ sơ không ở trạng thái cho phép thao tác này."));
        }
        assertThat(demLichSu(daTiepNhan)).isEqualTo(1);
        assertThat(jdbc.queryForObject("""
                SELECT n.TEN_DANG_NHAP FROM HO_SO h JOIN NGUOI_DUNG n ON n.ID = h.ID_CAN_BO WHERE h.ID = ?""",
                String.class, daTiepNhan)).isEqualTo("canbo1");
    }

    @Test
    void UT_127_receive_unknownOrDraft_returns404() throws Exception {
        for (Object id : new Object[] {themHoSo("DRAFT"), UUID.randomUUID(), "abc"}) {
            tiepNhan("canbo1", id).andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("MSG-E010"))
                    .andExpect(jsonPath("$.message").value("Không tìm thấy hồ sơ."));
        }
    }

    @Test
    void UT_128_receive_requiresOfficerToken() throws Exception {
        UUID id = themHoSo("SUBMITTED");
        mvc.perform(post(TIEP_NHAN, id)).andExpect(status().isUnauthorized());
        tiepNhan("001090000001", id).andExpect(status().isForbidden());
        assertThat(demLichSu(id)).isZero();
    }

    @Test
    void UT_129_approve_trimsNoteAndWritesHistory() throws Exception {
        UUID id = themHoSo("IN_REVIEW");
        quyetDinh("canbo1", id, "APPROVE", " Đủ hồ sơ hợp lệ ").andExpect(status().isOk())
                .andExpect(jsonPath("$.trangThai").value("APPROVED"))
                .andExpect(jsonPath("$.ghiChuCanBo").value("Đủ hồ sơ hợp lệ"))
                .andExpect(jsonPath("$.lichSu[*].thaoTac", contains("APPROVE")))
                .andExpect(jsonPath("$.lichSu[0].trangThaiTruoc").value("IN_REVIEW"))
                .andExpect(jsonPath("$.lichSu[0].trangThaiSau").value("APPROVED"))
                .andExpect(jsonPath("$.lichSu[0].ghiChu").value("Đủ hồ sơ hợp lệ"));
        quyetDinh("canbo1", themHoSo("IN_REVIEW"), "APPROVE", null).andExpect(status().isOk())
                .andExpect(jsonPath("$.ghiChuCanBo", nullValue()));
    }

    @Test
    void UT_130_131_rejectAndRequestSupplement_doNotCheckBasicInfo() throws Exception {
        quyetDinh("canbo1", themHoSo("IN_REVIEW", "TAM_TRU", "{}"), "REJECT", " Thiếu giấy tờ gốc ")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.trangThai").value("REJECTED"))
                .andExpect(jsonPath("$.ghiChuCanBo").value("Thiếu giấy tờ gốc"))
                .andExpect(jsonPath("$.lichSu[0].thaoTac").value("REJECT"))
                .andExpect(jsonPath("$.lichSu[0].trangThaiSau").value("REJECTED"));
        quyetDinh("canbo1", themHoSo("IN_REVIEW", "TAM_TRU", "{}"), "REQUEST_SUPPLEMENT", "Bổ sung ảnh 3x4 đúng chuẩn")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.trangThai").value("NEED_SUPPLEMENT"))
                .andExpect(jsonPath("$.ghiChuCanBo").value("Bổ sung ảnh 3x4 đúng chuẩn"))
                .andExpect(jsonPath("$.lichSu[0].thaoTac").value("REQUEST_SUPPLEMENT"))
                .andExpect(jsonPath("$.lichSu[0].trangThaiSau").value("NEED_SUPPLEMENT"));
    }

    @Test
    void UT_132_decide_invalidInput_returns400_withFields() throws Exception {
        UUID id = themHoSo("IN_REVIEW");
        String[][] danhSachSai = {
            {null, null, "quyetDinh", "Vui lòng chọn quyết định."},
            {"X", null, "quyetDinh", "Vui lòng chọn quyết định."},
            {"REJECT", " ", "ghiChu", "Vui lòng nhập Lý do từ chối."},
            {"REQUEST_SUPPLEMENT", null, "ghiChu", "Vui lòng nhập Nội dung yêu cầu bổ sung."},
            {"APPROVE", "a".repeat(1001), "ghiChu", "Ghi chú / lý do không được vượt quá 1000 ký tự."},
        };
        for (String[] sai : danhSachSai) {
            quyetDinh("canbo1", id, sai[0], sai[1]).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("MSG-E006"))
                    .andExpect(jsonPath("$.fields." + sai[2]).value(sai[3]));
        }
        quyetDinh("canbo1", id, "X", "a".repeat(1001))
                .andExpect(jsonPath("$.fields", hasKey("quyetDinh"))).andExpect(jsonPath("$.fields", hasKey("ghiChu")));
        kiemTraChuaXuLy(id);
        quyetDinh("canbo1", id, "APPROVE", "a".repeat(1000)).andExpect(status().isOk());
    }

    @Test
    void UT_133_decide_wrongStatusOrUnknown_returns409_or404() throws Exception {
        for (String trangThai : new String[] {"SUBMITTED", "APPROVED", "REJECTED", "NEED_SUPPLEMENT"}) {
            quyetDinh("canbo1", themHoSo(trangThai), "APPROVE", null).andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("MSG-E011"));
        }
        for (Object id : new Object[] {themHoSo("DRAFT"), UUID.randomUUID(), "abc"}) {
            quyetDinh("canbo1", id, "APPROVE", null).andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("MSG-E010"));
        }
    }

    @Test
    void UT_134_135_decide_anyOfficerOrAdmin_butNotCitizen() throws Exception {
        jdbc.update("""
                INSERT INTO NGUOI_DUNG (ID, TEN_DANG_NHAP, MAT_KHAU_BAM, HO_TEN, VAI_TRO, TRANG_THAI, NGUOI_TAO, NGUOI_SUA)
                SELECT gen_random_uuid(), 'canbo2', MAT_KHAU_BAM, 'Phạm Thị Dung', VAI_TRO, TRANG_THAI, ID, ID
                  FROM NGUOI_DUNG WHERE TEN_DANG_NHAP = 'canbo1'""");
        try {
            UUID id = themHoSo("SUBMITTED");
            tiepNhan("canbo1", id).andExpect(status().isOk());
            quyetDinh("canbo2", id, "APPROVE", null).andExpect(status().isOk())
                    .andExpect(jsonPath("$.tenCanBoXuLy").value("Lê Văn Cường"))
                    .andExpect(jsonPath("$.lichSu[*].tenNguoiThucHien", containsInAnyOrder("Lê Văn Cường", "Phạm Thị Dung")));
        } finally {
            jdbc.update("DELETE FROM HO_SO");
            jdbc.update("DELETE FROM NGUOI_DUNG WHERE TEN_DANG_NHAP = 'canbo2'");
        }
        quyetDinh("admin", themHoSo("IN_REVIEW"), "APPROVE", null).andExpect(status().isOk());
        UUID id = themHoSo("IN_REVIEW");
        quyetDinh("001090000001", id, "APPROVE", null).andExpect(status().isForbidden());
        mvc.perform(post(QUYET_DINH, id)).andExpect(status().isUnauthorized());
        kiemTraChuaXuLy(id);
    }

    @Test
    void UT_138_approve_basicInfoMismatch_returns400_andKeepsStatus() throws Exception {
        String[][] danhSachLech = {
            {"TAM_TRU", "{}", "Số CCCD (chưa nhập)"},
            {"TAM_TRU", TO_KHAI_KHOP.replace("001090000001", "001099999999"), "Số CCCD (không tồn tại trong dữ liệu dân cư)"},
            {"TAM_TRU", TO_KHAI_KHOP.replace("Văn An", "Văn B"), "Họ và tên"},
            {"TAM_VANG", "{\"soDdcn\": \"001090000001\", \"hoTen\": \"Người Khác\"}", "Họ và tên"},
        };
        for (String[] lech : danhSachLech) {
            UUID id = themHoSo("IN_REVIEW", lech[0], lech[1]);
            quyetDinh("canbo1", id, "APPROVE", null).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("MSG-E021"))
                    .andExpect(jsonPath("$.message").value(
                            "Không thể phê duyệt do thông tin cơ bản không khớp dữ liệu dân cư: " + lech[2] + "."));
            kiemTraChuaXuLy(id);
        }
    }

    @Test
    void UT_139_approve_formWithoutPhone_checksOnlyIdAndName() throws Exception {
        quyetDinh("canbo1", themHoSo("IN_REVIEW", "TAM_VANG",
                "{\"soDdcn\": \"001090000001\", \"hoTen\": \" nguyễn văn AN \"}"), "APPROVE", null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.trangThai").value("APPROVED"));
        quyetDinh("canbo1", themHoSo("IN_REVIEW", "GPLX", """
                {"soCccd": "001090000001", "hoTen": "Nguyễn Văn An", "soDienThoaiLienHe": "0912345601"}"""), "APPROVE", null)
                .andExpect(status().isOk());
    }

    /** SĐT liên hệ người dân được sửa; kê khai theo danh sách không có phần người đề nghị. */
    @Test
    void approve_allowsDifferentPhone() throws Exception {
        quyetDinh("canbo1", themHoSo("IN_REVIEW", "TAM_TRU", TO_KHAI_KHOP.replace("0912345601", "0999999999")), "APPROVE", null)
                .andExpect(status().isOk());
    }

    @Test
    void approve_listDeclaration_checksRepresentative() throws Exception {
        String khop = """
                {"truongHop": "THEO_DANH_SACH", "soDdcnDaiDien": "001090000001", "hoTenDaiDien": "Nguyễn Văn An"}""";
        quyetDinh("canbo1", themHoSo("IN_REVIEW", "TAM_TRU", khop), "APPROVE", null).andExpect(status().isOk());
        for (String toKhai : new String[] {"{\"truongHop\": \"THEO_DANH_SACH\"}",
                khop.replace("Nguyễn Văn An", "Người Khác"), khop.replace("001090000001", "999999999999")}) {
            UUID id = themHoSo("IN_REVIEW", "TAM_TRU", toKhai);
            quyetDinh("canbo1", id, "APPROVE", null).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("MSG-E021"));
            kiemTraChuaXuLy(id);
        }
        // Khóa "danhSach" chỉ có ở tạm trú: thủ tục khác không bỏ qua được kiểm tra bằng truongHop.
        UUID tamVang = themHoSo("IN_REVIEW", "TAM_VANG", "{\"truongHop\": \"THEO_DANH_SACH\"}");
        quyetDinh("canbo1", tamVang, "APPROVE", null).andExpect(status().isBadRequest());
        kiemTraChuaXuLy(tamVang);
    }

    @Test
    void approve_withoutResidentMapping_isRefused() throws Exception {
        String anhXa = jdbc.queryForObject(
                "SELECT ANH_XA_DIEN_SAN::text FROM THU_TUC WHERE MA_THU_TUC = 'TAM_TRU'", String.class);
        try {
            for (String thayThe : new String[] {null, "{\"subjects\": []}"}) {
                jdbc.update("UPDATE THU_TUC SET ANH_XA_DIEN_SAN = ?::jsonb WHERE MA_THU_TUC = 'TAM_TRU'", thayThe);
                UUID id = themHoSo("IN_REVIEW");
                quyetDinh("canbo1", id, "APPROVE", null).andExpect(status().isInternalServerError());
                kiemTraChuaXuLy(id);
            }
        } finally {
            jdbc.update("UPDATE THU_TUC SET ANH_XA_DIEN_SAN = ?::jsonb WHERE MA_THU_TUC = 'TAM_TRU'", anhXa);
        }
    }

    /** Mỗi dòng của kich-ban-phe-duyet.json: bảng đối chiếu và bước phê duyệt phải cho cùng một kết luận. */
    @TestFactory
    Stream<DynamicTest> approvalScenarios() throws Exception {
        JsonNode kichBan = json.readTree(new ClassPathResource("kich-ban-phe-duyet.json").getContentAsString(UTF_8));
        return kichBan.valueStream().map(k -> dynamicTest(k.path("ten").asString(), () -> {
            List<String> truongLech = k.path("truongLech").valueStream().map(JsonNode::asString).toList();
            UUID id = themHoSo("IN_REVIEW", k.path("maThuTuc").asString(), k.path("toKhai").toString());
            String doiChieu = mvc.perform(get("/api/ho-so/{id}/doi-chieu", id).header("Authorization", bearer("canbo1")))
                    .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(UTF_8);
            assertThat(json.readTree(doiChieu).path("truongLech").valueStream().map(JsonNode::asString).toList())
                    .isEqualTo(truongLech);
            ResultActions pheDuyet = quyetDinh("canbo1", id, "APPROVE", null);
            if (truongLech.isEmpty()) {
                pheDuyet.andExpect(status().isOk());
            } else {
                pheDuyet.andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("MSG-E021"));
                kiemTraChuaXuLy(id);
            }
        }));
    }

    /** Phê duyệt gửi đúng lúc cán bộ khác đang tiếp nhận thì vẫn phải kiểm tra thông tin cơ bản. */
    @Test
    void UT_187_approve_waitsForRowLock_thenChecksBasicInfo() throws Exception {
        UUID id = themHoSo("SUBMITTED", "TAM_TRU", "{}");
        CompletableFuture<ResultActions> pheDuyet = giaoDich.execute(trangThai -> {
            jdbc.update("UPDATE HO_SO SET TRANG_THAI = 'IN_REVIEW' WHERE ID = ?", id);
            var ketQua = CompletableFuture.supplyAsync(() -> {
                try {
                    return quyetDinh("canbo1", id, "APPROVE", null);
                } catch (Exception e) {
                    throw new CompletionException(e);
                }
            });
            // Chỉ kết thúc giao dịch khi yêu cầu phê duyệt đã đứng chờ khóa dòng hồ sơ.
            await().atMost(Duration.ofSeconds(4)).until(() -> jdbc.queryForObject(
                    "SELECT EXISTS (SELECT 1 FROM pg_locks WHERE NOT granted)", Boolean.class));
            return ketQua;
        });
        pheDuyet.get(10, TimeUnit.SECONDS).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("MSG-E021"));
        kiemTraChuaXuLy(id);
    }
}
