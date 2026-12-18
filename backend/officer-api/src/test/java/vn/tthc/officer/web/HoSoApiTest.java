/* DD-API-OFF-001, 002, 004 – danh sách, chi tiết hồ sơ, tải tệp phía cán bộ (UT-081..UT-090). */
package vn.tthc.officer.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import vn.tthc.officer.repo.NguoiDungRepository;
import vn.tthc.officer.security.JwtService;
import vn.tthc.officer.service.LuuTruException;
import vn.tthc.officer.service.LuuTruService;
import vn.tthc.officer.test.Fixtures;
import vn.tthc.officer.test.PostgresTestcontainer;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestcontainer.class)
@ActiveProfiles("test")
class HoSoApiTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;
    @Autowired JwtService jwt;
    @Autowired NguoiDungRepository users;
    @MockitoBean LuuTruService storage;

    String officer;

    @BeforeEach
    void setUp() throws Exception {
        Fixtures.clean(jdbc);
        officer = Fixtures.officerToken(mvc, json);
    }

    JsonNode getJson(String url, Object... vars) throws Exception {
        return json.readTree(mvc.perform(get(url, vars).header("Authorization", officer))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
    }

    UUID[] sample() {
        UUID late = Fixtures.application(jdbc, "TAM_TRU", Fixtures.CONGDAN1, "SUBMITTED", "{}",
                LocalDate.of(2026, 12, 20), Instant.parse("2026-12-10T01:00:00Z"));
        UUID earlySubmit = Fixtures.application(jdbc, "TAM_VANG", Fixtures.CONGDAN2, "SUBMITTED", "{}",
                LocalDate.of(2026, 12, 18), Instant.parse("2026-12-11T01:00:00Z"));
        UUID lateSubmit = Fixtures.application(jdbc, "GPLX", Fixtures.CONGDAN1, "SUBMITTED", "{}",
                LocalDate.of(2026, 12, 18), Instant.parse("2026-12-11T05:00:00Z"));
        Fixtures.application(jdbc, "TAM_TRU", Fixtures.CONGDAN1, "DRAFT", "{}", null, null);
        UUID approved = Fixtures.application(jdbc, "TAM_TRU", Fixtures.CONGDAN2, "APPROVED", "{}",
                LocalDate.of(2026, 12, 15), Instant.parse("2026-12-01T01:00:00Z"));
        return new UUID[] {earlySubmit, lateSubmit, late, approved};
    }

    @Test
    void UT_081_default_list_is_submitted_sorted_by_due_date() throws Exception {
        UUID[] ids = sample();
        JsonNode res = getJson("/api/applications");
        JsonNode items = res.get("items");
        assertThat(items).hasSize(3);
        assertThat(items.get(0).get("id").asString()).isEqualTo(ids[0].toString());
        assertThat(items.get(1).get("id").asString()).isEqualTo(ids[1].toString());
        assertThat(items.get(2).get("id").asString()).isEqualTo(ids[2].toString());
        assertThat(items.get(0).get("applicantName").asString()).isEqualTo("Trần Thị Bình");
        assertThat(items.get(0).get("applicantCitizenId").asString()).isEqualTo("001090000002");
        assertThat(items.get(0).get("procedureCode").asString()).isEqualTo("TAM_VANG");
        assertThat(items.get(0).get("status").asString()).isEqualTo("SUBMITTED");
        assertThat(res.get("totalItems").asLong()).isEqualTo(3);
    }

    @Test
    void UT_082_filter_and_paging() throws Exception {
        UUID[] ids = sample();
        JsonNode res = json.readTree(mvc.perform(get("/api/applications").header("Authorization", officer)
                        .param("status", "APPROVED").param("page", "0").param("size", "2"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertThat(res.get("items")).hasSize(1);
        assertThat(res.get("items").get(0).get("id").asString()).isEqualTo(ids[3].toString());
        assertThat(res.get("totalItems").asLong()).isEqualTo(1);
        assertThat(res.get("size").asInt()).isEqualTo(2);
    }

    @Test
    void UT_083_invalid_params_return_400() throws Exception {
        mvc.perform(get("/api/applications").header("Authorization", officer)
                        .param("status", "DRAFT").param("page", "-1").param("size", "101"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MSG-E006"))
                .andExpect(jsonPath("$.fields.status").value("Trạng thái không đúng định dạng."))
                .andExpect(jsonPath("$.fields.page").exists())
                .andExpect(jsonPath("$.fields.size").exists());
    }

    @Test
    void UT_084_requires_officer_token() throws Exception {
        mvc.perform(get("/api/applications")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/applications").header("Authorization", Fixtures.citizenToken(jwt, users)))
                .andExpect(status().isForbidden());
    }

    @Test
    void UT_085_detail_contains_form_documents_and_history() throws Exception {
        UUID id = Fixtures.submitted(jdbc, "TAM_TRU", Fixtures.CONGDAN1, "{\"hoTen\":\"Nguyễn Văn An\"}");
        Fixtures.document(jdbc, id, "CT01", "to-khai-ct01.pdf", Fixtures.CONGDAN1);
        Fixtures.document(jdbc, id, "CHO_O_HOP_PHAP", "hop-dong-thue-nha.pdf", Fixtures.CONGDAN1);
        Fixtures.event(jdbc, id, "SUBMIT", "DRAFT", "SUBMITTED", Fixtures.CONGDAN1, Instant.parse("2026-12-17T02:00:00Z"));
        Fixtures.event(jdbc, id, "CREATE", null, "DRAFT", Fixtures.CONGDAN1, Instant.parse("2026-12-17T01:00:00Z"));
        JsonNode res = getJson("/api/applications/{id}", id);
        assertThat(res.get("status").asString()).isEqualTo("SUBMITTED");
        assertThat(res.get("code").asString()).startsWith("HS-");
        assertThat(res.get("formData").get("hoTen").asString()).isEqualTo("Nguyễn Văn An");
        assertThat(res.get("formSchema").isObject()).isTrue();
        assertThat(res.get("requiredDocuments").isArray()).isTrue();
        assertThat(res.get("applicantName").asString()).isEqualTo("Nguyễn Văn An");
        assertThat(res.get("applicantCitizenId").asString()).isEqualTo("001090000001");
        assertThat(res.get("documents")).hasSize(2);
        assertThat(res.get("events")).hasSize(2);
        assertThat(res.get("events").get(0).get("action").asString()).isEqualTo("CREATE");
        assertThat(res.get("events").get(1).get("actorName").asString()).isEqualTo("Nguyễn Văn An");
    }

    @Test
    void UT_086_detail_of_draft_or_unknown_returns_404() throws Exception {
        UUID draft = Fixtures.application(jdbc, "TAM_TRU", Fixtures.CONGDAN1, "DRAFT", "{}", null, null);
        for (String id : new String[] {"abc", UUID.randomUUID().toString(), draft.toString()}) {
            mvc.perform(get("/api/applications/{id}", id).header("Authorization", officer))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("MSG-E010"))
                    .andExpect(jsonPath("$.message").value("Không tìm thấy hồ sơ."));
        }
    }

    @Test
    void UT_087_detail_with_citizen_token_returns_403() throws Exception {
        UUID id = Fixtures.submitted(jdbc, "TAM_TRU", Fixtures.CONGDAN1, "{}");
        mvc.perform(get("/api/applications/{id}", id).header("Authorization", Fixtures.citizenToken(jwt, users)))
                .andExpect(status().isForbidden());
    }

    @Test
    void UT_088_download_returns_bytes_and_safe_headers() throws Exception {
        UUID id = Fixtures.submitted(jdbc, "TAM_TRU", Fixtures.CONGDAN1, "{}");
        UUID doc = Fixtures.document(jdbc, id, "CT01", "Tờ khai CT01.pdf", Fixtures.CONGDAN1);
        when(storage.get("applications/" + id + "/" + doc)).thenReturn(new byte[] {1, 2, 3, 4, 5});
        mvc.perform(get("/api/applications/{id}/documents/{docId}", id, doc).header("Authorization", officer))
                .andExpect(status().isOk())
                .andExpect(content().bytes(new byte[] {1, 2, 3, 4, 5}))
                .andExpect(header().string("Content-Type", "application/pdf"))
                .andExpect(header().string("Content-Disposition",
                        org.hamcrest.Matchers.containsString("filename*=UTF-8''T%E1%BB%9D%20khai%20CT01.pdf")))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"));
    }

    @Test
    void UT_089_download_of_other_application_or_draft_returns_404() throws Exception {
        UUID a = Fixtures.submitted(jdbc, "TAM_TRU", Fixtures.CONGDAN1, "{}");
        UUID b = Fixtures.submitted(jdbc, "TAM_TRU", Fixtures.CONGDAN2, "{}");
        UUID docA = Fixtures.document(jdbc, a, "CT01", "a.pdf", Fixtures.CONGDAN1);
        UUID draft = Fixtures.application(jdbc, "TAM_TRU", Fixtures.CONGDAN1, "DRAFT", "{}", null, null);
        UUID docDraft = Fixtures.document(jdbc, draft, "CT01", "d.pdf", Fixtures.CONGDAN1);
        String[][] cases = {{b.toString(), docA.toString()}, {draft.toString(), docDraft.toString()}, {a.toString(), "x"}};
        for (String[] c : cases) {
            mvc.perform(get("/api/applications/{id}/documents/{docId}", c[0], c[1]).header("Authorization", officer))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("MSG-E010"))
                    .andExpect(jsonPath("$.message").value("Không tìm thấy tệp đính kèm."));
        }
    }

    @Test
    void UT_137_filter_all_excludes_draft_and_includes_assignee_name() throws Exception {
        UUID[] ids = sample();
        UUID canbo1Id = users.findByUsername("canbo1").orElseThrow().id();
        jdbc.update("UPDATE HO_SO SET ID_CAN_BO = ? WHERE ID = ?", canbo1Id, ids[3]);

        JsonNode res = json.readTree(mvc.perform(get("/api/applications").header("Authorization", officer)
                        .param("status", "ALL"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        JsonNode items = res.get("items");
        assertThat(items).hasSize(4);
        assertThat(res.get("totalItems").asLong()).isEqualTo(4);
        for (JsonNode item : items) {
            assertThat(item.get("status").asString()).isNotEqualTo("DRAFT");
        }
        assertThat(items.get(0).get("id").asString()).isEqualTo(ids[3].toString());
        assertThat(items.get(0).get("assigneeName").asString()).isEqualTo("Lê Văn Cường");
        assertThat(items.get(1).get("assigneeName").isNull()).isTrue();
    }

    @Test
    void UT_090_download_storage_failure_returns_503() throws Exception {
        UUID id = Fixtures.submitted(jdbc, "TAM_TRU", Fixtures.CONGDAN1, "{}");
        UUID doc = Fixtures.document(jdbc, id, "CT01", "a.pdf", Fixtures.CONGDAN1);
        when(storage.get(org.mockito.ArgumentMatchers.anyString())).thenThrow(new LuuTruException("x", null));
        mvc.perform(get("/api/applications/{id}/documents/{docId}", id, doc).header("Authorization", officer))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("MSG-E999"));
    }
}
