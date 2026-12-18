/* DD-API-OFF-008, 009, 002 v0.3 – tiếp nhận, phê duyệt, từ chối, yêu cầu bổ sung (UT-125..UT-136). */
package vn.tthc.officer.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.UUID;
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
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import vn.tthc.officer.repo.NguoiDungRepository;
import vn.tthc.officer.security.JwtService;
import vn.tthc.officer.service.LuuTruService;
import vn.tthc.officer.test.Fixtures;
import vn.tthc.officer.test.PostgresTestcontainer;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestcontainer.class)
@ActiveProfiles("test")
class HoSoXuLyApiTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;
    @Autowired JwtService jwt;
    @Autowired NguoiDungRepository users;
    @MockitoBean LuuTruService storage;

    String officer1;
    String officer2;
    String admin;

    @BeforeEach
    void setUp() throws Exception {
        Fixtures.clean(jdbc);
        jdbc.update("DELETE FROM NGUOI_DUNG WHERE TEN_DANG_NHAP = 'canbo2'");
        UUID id2 = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO NGUOI_DUNG (ID, TEN_DANG_NHAP, MAT_KHAU_BAM, HO_TEN, VAI_TRO, DON_VI, TRANG_THAI, NGUOI_TAO, NGUOI_SUA)
                VALUES (?, 'canbo2', '$2a$10$fRTmfSHbT298kz3YXuJiheiaNK89Zox1w9kp/f3TIxa7McCwYYnXe',
                        'Phạm Thị Dung', 'OFFICER', 'Công an phường Ba Đình', 'ACTIVE', ?, ?)""", id2, id2, id2);
        officer1 = Fixtures.officerToken(mvc, json);
        officer2 = "Bearer " + jwt.issue(users.findByUsername("canbo2").orElseThrow()).value();
        admin = "Bearer " + jwt.issue(users.findByUsername("admin").orElseThrow()).value();
    }

    @AfterEach
    void tearDown() {
        Fixtures.clean(jdbc);
        jdbc.update("DELETE FROM NGUOI_DUNG WHERE TEN_DANG_NHAP = 'canbo2'");
    }

    private UUID submittedApp() {
        return submittedApp("TAM_TRU",
                "{\"soDinhDanh\":\"001090000001\",\"hoTen\":\"Nguyễn Văn An\",\"sdtLienHe\":\"0912345601\"}");
    }

    private UUID submittedApp(String procedureCode, String formData) {
        UUID id = Fixtures.submitted(jdbc, procedureCode, Fixtures.CONGDAN1, formData);
        Fixtures.event(jdbc, id, "CREATE", null, "DRAFT", Fixtures.CONGDAN1, Instant.parse("2026-12-17T01:00:00Z"));
        Fixtures.event(jdbc, id, "SUBMIT", "DRAFT", "SUBMITTED", Fixtures.CONGDAN1, Instant.parse("2026-12-17T02:00:00Z"));
        return id;
    }

    private JsonNode receiveBy(UUID id, String token) throws Exception {
        String body = mvc.perform(post("/api/applications/{id}/receive", id).header("Authorization", token))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return json.readTree(body);
    }

    @Test
    void UT_125_receive_submitted_moves_to_in_review_and_records_history() throws Exception {
        UUID id = submittedApp();
        JsonNode res = receiveBy(id, officer1);
        assertThat(res.get("status").asString()).isEqualTo("IN_REVIEW");
        assertThat(res.get("assigneeName").asString()).isEqualTo("Lê Văn Cường");
        assertThat(res.get("assigneeId").asString()).isNotBlank();
        JsonNode last = res.get("events").get(res.get("events").size() - 1);
        assertThat(last.get("action").asString()).isEqualTo("RECEIVE");
        assertThat(last.get("fromStatus").asString()).isEqualTo("SUBMITTED");
        assertThat(last.get("toStatus").asString()).isEqualTo("IN_REVIEW");
        assertThat(last.get("actorName").asString()).isEqualTo("Lê Văn Cường");
    }

    @Test
    void UT_126_receive_non_submitted_returns_409_MSG_E011() throws Exception {
        UUID id = submittedApp();
        receiveBy(id, officer1);
        mvc.perform(post("/api/applications/{id}/receive", id).header("Authorization", officer2))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MSG-E011"))
                .andExpect(jsonPath("$.message").value("Hồ sơ không ở trạng thái cho phép thao tác này."));
    }

    @Test
    void UT_127_receive_draft_or_unknown_returns_404_MSG_E010() throws Exception {
        UUID draft = Fixtures.application(jdbc, "TAM_TRU", Fixtures.CONGDAN1, "DRAFT", "{}", null, null);
        for (String id : new String[] {"abc", UUID.randomUUID().toString(), draft.toString()}) {
            mvc.perform(post("/api/applications/{id}/receive", id).header("Authorization", officer1))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("MSG-E010"));
        }
    }

    @Test
    void UT_128_receive_requires_officer_token() throws Exception {
        UUID id = submittedApp();
        mvc.perform(post("/api/applications/{id}/receive", id)).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/applications/{id}/receive", id).header("Authorization", Fixtures.citizenToken(jwt, users)))
                .andExpect(status().isForbidden());
    }

    @Test
    void UT_129_decide_approve_with_and_without_note() throws Exception {
        UUID id1 = submittedApp();
        receiveBy(id1, officer1);
        String body1 = mvc.perform(post("/api/applications/{id}/decision", id1).header("Authorization", officer1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"APPROVE\",\"note\":\" Đủ hồ sơ hợp lệ \"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        JsonNode res1 = json.readTree(body1);
        assertThat(res1.get("status").asString()).isEqualTo("APPROVED");
        assertThat(res1.get("officerNote").asString()).isEqualTo("Đủ hồ sơ hợp lệ");
        assertThat(res1.get("events").get(res1.get("events").size() - 1).get("action").asString()).isEqualTo("APPROVE");

        UUID id2 = submittedApp();
        receiveBy(id2, officer1);
        String body2 = mvc.perform(post("/api/applications/{id}/decision", id2).header("Authorization", officer1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"APPROVE\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        JsonNode res2 = json.readTree(body2);
        assertThat(res2.get("status").asString()).isEqualTo("APPROVED");
        assertThat(res2.get("officerNote").isNull()).isTrue();
    }

    @Test
    void UT_130_decide_reject_trims_note_and_records_history() throws Exception {
        UUID id = submittedApp();
        receiveBy(id, officer1);
        String body = mvc.perform(post("/api/applications/{id}/decision", id).header("Authorization", officer1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"REJECT\",\"note\":\" Thiếu giấy tờ gốc \"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        JsonNode res = json.readTree(body);
        assertThat(res.get("status").asString()).isEqualTo("REJECTED");
        assertThat(res.get("officerNote").asString()).isEqualTo("Thiếu giấy tờ gốc");
        JsonNode last = res.get("events").get(res.get("events").size() - 1);
        assertThat(last.get("action").asString()).isEqualTo("REJECT");
        assertThat(last.get("comment").asString()).isEqualTo("Thiếu giấy tờ gốc");
    }

    @Test
    void UT_131_decide_request_supplement_moves_to_need_supplement() throws Exception {
        UUID id = submittedApp();
        receiveBy(id, officer1);
        String body = mvc.perform(post("/api/applications/{id}/decision", id).header("Authorization", officer1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"REQUEST_SUPPLEMENT\",\"note\":\"Bổ sung ảnh 3x4 đúng chuẩn\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        JsonNode res = json.readTree(body);
        assertThat(res.get("status").asString()).isEqualTo("NEED_SUPPLEMENT");
        assertThat(res.get("officerNote").asString()).isEqualTo("Bổ sung ảnh 3x4 đúng chuẩn");
        assertThat(res.get("events").get(res.get("events").size() - 1).get("action").asString())
                .isEqualTo("REQUEST_SUPPLEMENT");
    }

    @Test
    void UT_132_decide_validation_errors_and_1000_char_boundary() throws Exception {
        UUID id = submittedApp();
        receiveBy(id, officer1);

        mvc.perform(post("/api/applications/{id}/decision", id).header("Authorization", officer1)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MSG-E006"))
                .andExpect(jsonPath("$.fields.decision").value("Vui lòng chọn quyết định."));

        mvc.perform(post("/api/applications/{id}/decision", id).header("Authorization", officer1)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"decision\":\"X\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.decision").exists());

        mvc.perform(post("/api/applications/{id}/decision", id).header("Authorization", officer1)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"decision\":\"REJECT\",\"note\":\"   \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.note").value("Vui lòng nhập Lý do từ chối."));

        mvc.perform(post("/api/applications/{id}/decision", id).header("Authorization", officer1)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"decision\":\"REQUEST_SUPPLEMENT\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.note").value("Vui lòng nhập Nội dung yêu cầu bổ sung."));

        String over1000 = "a".repeat(1001);
        mvc.perform(post("/api/applications/{id}/decision", id).header("Authorization", officer1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"APPROVE\",\"note\":\"" + over1000 + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.note").value("Ghi chú / lý do không được vượt quá 1000 ký tự."));

        String exact1000 = "b".repeat(1000);
        mvc.perform(post("/api/applications/{id}/decision", id).header("Authorization", officer1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"APPROVE\",\"note\":\"" + exact1000 + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));
    }

    @Test
    void UT_133_decide_wrong_status_409_and_draft_or_unknown_404() throws Exception {
        UUID submitted = submittedApp();
        UUID draft = Fixtures.application(jdbc, "TAM_TRU", Fixtures.CONGDAN1, "DRAFT", "{}", null, null);
        mvc.perform(post("/api/applications/{id}/decision", submitted).header("Authorization", officer1)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"decision\":\"APPROVE\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MSG-E011"));

        for (String bad : new String[] {draft.toString(), UUID.randomUUID().toString()}) {
            mvc.perform(post("/api/applications/{id}/decision", bad).header("Authorization", officer1)
                            .contentType(MediaType.APPLICATION_JSON).content("{\"decision\":\"APPROVE\"}"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("MSG-E010"));
        }
    }

    @Test
    void UT_134_decide_by_another_officer_succeeds_per_QA48() throws Exception {
        UUID id = submittedApp();
        receiveBy(id, officer1);
        String body = mvc.perform(post("/api/applications/{id}/decision", id).header("Authorization", officer2)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"decision\":\"APPROVE\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        JsonNode res = json.readTree(body);
        assertThat(res.get("status").asString()).isEqualTo("APPROVED");
        assertThat(res.get("events").get(res.get("events").size() - 1).get("actorName").asString())
                .isEqualTo("Phạm Thị Dung");
    }

    @Test
    void UT_135_decide_by_admin_succeeds() throws Exception {
        UUID id = submittedApp();
        receiveBy(id, officer1);
        mvc.perform(post("/api/applications/{id}/decision", id).header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"decision\":\"APPROVE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));
    }

    @Test
    void UT_136_detail_includes_assignee_and_officer_note() throws Exception {
        UUID sub = submittedApp();
        String subBody = mvc.perform(get("/api/applications/{id}", sub).header("Authorization", officer1))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        JsonNode subJson = json.readTree(subBody);
        assertThat(subJson.get("assigneeId").isNull()).isTrue();
        assertThat(subJson.get("assigneeName").isNull()).isTrue();
        assertThat(subJson.get("officerNote").isNull()).isTrue();

        receiveBy(sub, officer1);
        mvc.perform(post("/api/applications/{id}/decision", sub).header("Authorization", officer1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"APPROVE\",\"note\":\"Đã kiểm tra\"}"))
                .andExpect(status().isOk());

        String doneBody = mvc.perform(get("/api/applications/{id}", sub).header("Authorization", officer1))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        JsonNode doneJson = json.readTree(doneBody);
        assertThat(doneJson.get("assigneeId").asString()).isNotBlank();
        assertThat(doneJson.get("assigneeName").asString()).isEqualTo("Lê Văn Cường");
        assertThat(doneJson.get("officerNote").asString()).isEqualTo("Đã kiểm tra");
    }

    @Test
    void UT_138_approve_blocks_when_basic_info_mismatches() throws Exception {
        UUID missingCccd = submittedApp("TAM_TRU",
                "{\"soDinhDanh\":\"099999999999\",\"hoTen\":\"Nguyễn Văn An\",\"sdtLienHe\":\"0912345601\"}");
        receiveBy(missingCccd, officer1);
        mvc.perform(post("/api/applications/{id}/decision", missingCccd).header("Authorization", officer1)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"decision\":\"APPROVE\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MSG-E021"));

        UUID wrongNameAndPhone = submittedApp("TAM_TRU",
                "{\"soDinhDanh\":\"001090000001\",\"hoTen\":\"Nguyễn Văn Sai\",\"sdtLienHe\":\"0999999999\"}");
        receiveBy(wrongNameAndPhone, officer1);
        mvc.perform(post("/api/applications/{id}/decision", wrongNameAndPhone).header("Authorization", officer1)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"decision\":\"APPROVE\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MSG-E021"))
                .andExpect(jsonPath("$.message").value("Không thể phê duyệt do thông tin cơ bản không khớp dữ liệu dân cư: Họ và tên, Số điện thoại."));

        String status = jdbc.queryForObject("SELECT TRANG_THAI FROM HO_SO WHERE ID = ?", String.class, wrongNameAndPhone);
        assertThat(status).isEqualTo("IN_REVIEW");
    }

    @Test
    void UT_139_approve_tam_vang_without_phone_field_succeeds() throws Exception {
        UUID tamVang = submittedApp("TAM_VANG", "{\"soDdcn\":\"001090000001\",\"hoTen\":\"Nguyễn Văn An\",\"soDienThoaiCoQuan\":\"02438889999\"}");
        receiveBy(tamVang, officer1);
        mvc.perform(post("/api/applications/{id}/decision", tamVang).header("Authorization", officer1)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"decision\":\"APPROVE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));

        UUID tamVangNoPhone = submittedApp("TAM_VANG", "{\"soDdcn\":\"001090000001\",\"hoTen\":\"Nguyễn Văn An\"}");
        receiveBy(tamVangNoPhone, officer1);
        mvc.perform(post("/api/applications/{id}/decision", tamVangNoPhone).header("Authorization", officer1)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"decision\":\"APPROVE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));
    }

    @Test
    void UT_140_auto_reject_mismatch_applications() throws Exception {
        UUID badSub = submittedApp("TAM_TRU",
                "{\"soDinhDanh\":\"001090000001\",\"hoTen\":\"Nguyễn Văn An\",\"sdtLienHe\":\"0988888888\"}");
        String badCode = jdbc.queryForObject("SELECT MA_HO_SO FROM HO_SO WHERE ID = ?", String.class, badSub);

        UUID goodInReview = submittedApp("TAM_TRU",
                "{\"soDinhDanh\":\"001090000001\",\"hoTen\":\"Nguyễn Văn An\",\"sdtLienHe\":\"0912345601\"}");
        receiveBy(goodInReview, officer1);

        UUID goodTamVang = submittedApp("TAM_VANG", "{\"soDdcn\":\"001090000001\",\"hoTen\":\"Nguyễn Văn An\"}");
        UUID badDraft = Fixtures.application(jdbc, "TAM_TRU", Fixtures.CONGDAN1, "DRAFT",
                "{\"soDinhDanh\":\"001090000001\",\"hoTen\":\"Sai\"}", null, null);
        UUID badApproved = Fixtures.application(jdbc, "TAM_TRU", Fixtures.CONGDAN1, "APPROVED",
                "{\"soDinhDanh\":\"001090000001\",\"hoTen\":\"Sai\"}",
                java.time.LocalDate.of(2026, 12, 24), Instant.parse("2026-12-17T02:00:00Z"));

        String body = mvc.perform(post("/api/applications/auto-reject-mismatch").header("Authorization", officer1))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        JsonNode res = json.readTree(body);
        assertThat(res.get("checkedCount").asInt()).isEqualTo(3);
        assertThat(res.get("rejectedCount").asInt()).isEqualTo(1);
        assertThat(res.get("rejectedCodes").get(0).asString()).isEqualTo(badCode);

        String detailBody = mvc.perform(get("/api/applications/{id}", badSub).header("Authorization", officer1))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        JsonNode detail = json.readTree(detailBody);
        assertThat(detail.get("status").asString()).isEqualTo("REJECTED");
        assertThat(detail.get("officerNote").asString()).contains("Số điện thoại");
        JsonNode last = detail.get("events").get(detail.get("events").size() - 1);
        assertThat(last.get("action").asString()).isEqualTo("AUTO_REJECT");

        assertThat(jdbc.queryForObject("SELECT TRANG_THAI FROM HO_SO WHERE ID = ?", String.class, goodInReview))
                .isEqualTo("IN_REVIEW");
        assertThat(jdbc.queryForObject("SELECT TRANG_THAI FROM HO_SO WHERE ID = ?", String.class, goodTamVang))
                .isEqualTo("SUBMITTED");
        assertThat(jdbc.queryForObject("SELECT TRANG_THAI FROM HO_SO WHERE ID = ?", String.class, badDraft))
                .isEqualTo("DRAFT");
        assertThat(jdbc.queryForObject("SELECT TRANG_THAI FROM HO_SO WHERE ID = ?", String.class, badApproved))
                .isEqualTo("APPROVED");
    }
}
