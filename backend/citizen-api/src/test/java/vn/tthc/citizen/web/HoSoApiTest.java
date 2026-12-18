/*
 * DD-API-CIT-002..009 & DD-API-CIT-010 – API hồ sơ của người dân (UT-025..UT-051, UT-053..UT-058, UT-065..068,
 * UT-109).
 */
package vn.tthc.citizen.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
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

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import vn.tthc.citizen.repo.ThuTucRepository;
import vn.tthc.citizen.service.HanGiaiQuyetCalculator;
import vn.tthc.citizen.service.LuuTruException;
import vn.tthc.citizen.service.LuuTruService;
import vn.tthc.citizen.test.PostgresTestcontainer;
import vn.tthc.citizen.test.TestAccounts;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestcontainer.class)
@ActiveProfiles("test")
@ExtendWith(OutputCaptureExtension.class)
class HoSoApiTest {

    static final ZoneId VN = ZoneId.of("Asia/Ho_Chi_Minh");
    static final byte[] PDF = "%PDF-1.4\n%mau\n".getBytes();
    static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0};
    static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 0x10};

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;
    @Autowired ThuTucRepository procedures;
    @MockitoBean LuuTruService storage;

    String citizen1;
    String citizen2;

    @BeforeEach
    void login() throws Exception {
        reset(storage);
        citizen1 = token("001090000001");
        citizen2 = token("001090000002");
    }

    String token(String username) throws Exception {
        String body = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"Congdan@123\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return "Bearer " + json.readTree(body).get("accessToken").asString();
    }

    JsonNode read(ResultActions r) throws Exception {
        return json.readTree(r.andReturn().getResponse().getContentAsString());
    }

    ResultActions create(String token, String body) throws Exception {
        return mvc.perform(post("/api/applications").header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    String draft(String token, String procedureCode) throws Exception {
        return read(create(token, "{\"procedureCode\":\"" + procedureCode + "\",\"formData\":{\"hoTen\":\"A\"}}")
                .andExpect(status().isCreated())).get("id").asString();
    }

    ResultActions upload(String token, String id, String docCode, String fileName, byte[] bytes) throws Exception {
        var req = multipart("/api/applications/{id}/documents", id).header("Authorization", token);
        if (docCode != null) {
            req.param("docCode", docCode);
        }
        if (fileName != null) {
            req.file(new MockMultipartFile("file", fileName, "application/octet-stream", bytes));
        }
        return mvc.perform(req);
    }

    String uploadOk(String token, String id, String docCode) throws Exception {
        return read(upload(token, id, docCode, "tep.pdf", PDF).andExpect(status().isCreated())).get("id").asString();
    }

    ResultActions submit(String token, String id) throws Exception {
        return mvc.perform(post("/api/applications/{id}/submit", id).header("Authorization", token));
    }

    String submittedTamTru(String token) throws Exception {
        String id = draft(token, "TAM_TRU");
        uploadOk(token, id, "CT01");
        uploadOk(token, id, "CHO_O_HOP_PHAP");
        submit(token, id).andExpect(status().isOk());
        return id;
    }

    static byte[] pdfOfSize(int size) {
        byte[] b = new byte[size];
        Arrays.fill(b, (byte) ' ');
        System.arraycopy(PDF, 0, b, 0, PDF.length);
        return b;
    }

    static byte[] pngOfSize(int size) {
        byte[] b = new byte[size];
        System.arraycopy(PNG, 0, b, 0, PNG.length);
        return b;
    }

    @Test
    void UT_025_create_draft_returns_detail_with_create_event() throws Exception {
        int version = procedures.findByCode("TAM_TRU").orElseThrow().getVersion();
        create(citizen1, "{\"procedureCode\":\"TAM_TRU\",\"formData\":{\"hoTen\":\"A\"}}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.code").value(nullValue()))
                .andExpect(jsonPath("$.formVersion").value(version))
                .andExpect(jsonPath("$.formData.hoTen").value("A"))
                .andExpect(jsonPath("$.formSchema.components").isArray())
                .andExpect(jsonPath("$.events[0].action").value("CREATE"))
                .andExpect(jsonPath("$.events[0].toStatus").value("DRAFT"));
    }

    @Test
    void UT_026_create_invalid_input_returns_field_errors() throws Exception {
        create(citizen1, "{}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MSG-E006"))
                .andExpect(jsonPath("$.fields.procedureCode").value("Vui lòng chọn thủ tục."));
        create(citizen1, "{\"procedureCode\":\"TAM_TRU\",\"formData\":[1]}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.formData").value("Dữ liệu tờ khai không đúng định dạng."));
    }

    @Test
    void UT_027_create_unknown_or_inactive_procedure_returns_404() throws Exception {
        for (String code : new String[] {"KHONG_CO", "THUONG_TRU"}) {
            create(citizen1, "{\"procedureCode\":\"" + code + "\"}")
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("MSG-E010"))
                    .andExpect(jsonPath("$.message").value("Không tìm thấy thủ tục."));
        }
    }

    @Test
    void UT_028_create_without_token_returns_401() throws Exception {
        mvc.perform(post("/api/applications").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"procedureCode\":\"TAM_TRU\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void UT_029_update_draft_saves_form_data() throws Exception {
        String id = draft(citizen1, "TAM_TRU");
        mvc.perform(put("/api/applications/{id}", id).header("Authorization", citizen1)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"formData\":{\"hoTen\":\"B\"}}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.formData.hoTen").value("B"));
        String stored = jdbc.queryForObject("SELECT DU_LIEU_TO_KHAI ->> 'hoTen' FROM HO_SO WHERE ID = ?::uuid",
                String.class, id);
        assertThat(stored).isEqualTo("B");
        Boolean later = jdbc.queryForObject(
                "SELECT NGAY_SUA >= NGAY_TAO FROM HO_SO WHERE ID = ?::uuid", Boolean.class, id);
        assertThat(later).isTrue();
    }

    @Test
    void UT_030_update_other_users_or_invalid_id_returns_404() throws Exception {
        String id = draft(citizen1, "TAM_TRU");
        for (String target : new String[] {id, "abc"}) {
            mvc.perform(put("/api/applications/{id}", target).header("Authorization", citizen2)
                            .contentType(MediaType.APPLICATION_JSON).content("{\"formData\":{}}"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("MSG-E010"))
                    .andExpect(jsonPath("$.message").value("Không tìm thấy hồ sơ."));
        }
    }

    @Test
    void UT_031_update_submitted_returns_409() throws Exception {
        String id = submittedTamTru(citizen1);
        mvc.perform(put("/api/applications/{id}", id).header("Authorization", citizen1)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"formData\":{}}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MSG-E011"));
    }

    @Test
    void UT_032_update_invalid_form_data_returns_400() throws Exception {
        String id = draft(citizen1, "TAM_TRU");
        for (String body : new String[] {"{}", "{\"formData\":\"x\"}"}) {
            mvc.perform(put("/api/applications/{id}", id).header("Authorization", citizen1)
                            .contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("MSG-E006"))
                    .andExpect(jsonPath("$.fields.formData").exists());
        }
    }

    @Test
    void UT_033_upload_pdf_stores_object_and_row() throws Exception {
        String id = draft(citizen1, "TAM_TRU");
        JsonNode doc = read(upload(citizen1, id, "CT01", "to-khai.pdf", PDF)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.contentType").value("application/pdf"))
                .andExpect(jsonPath("$.sizeBytes").value(PDF.length))
                .andExpect(jsonPath("$.fileName").value("to-khai.pdf")));
        String docId = doc.get("id").asString();
        verify(storage).put(eq("applications/" + id + "/" + docId + ".pdf"), any(), eq("application/pdf"));
        Integer rows = jdbc.queryForObject(
                "SELECT count(*) FROM TEP_HO_SO WHERE ID_HO_SO = ?::uuid", Integer.class, id);
        assertThat(rows).isEqualTo(1);
    }

    @Test
    void UT_034_upload_missing_or_unknown_doc_code_returns_400() throws Exception {
        String id = draft(citizen1, "TAM_TRU");
        upload(citizen1, id, null, "a.pdf", PDF)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MSG-E008"))
                .andExpect(jsonPath("$.message").value("Vui lòng chọn thành phần hồ sơ."));
        upload(citizen1, id, "KHONG_CO", "a.pdf", PDF)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MSG-E014"));
    }

    @Test
    void UT_035_upload_missing_or_empty_file_returns_400() throws Exception {
        String id = draft(citizen1, "TAM_TRU");
        upload(citizen1, id, "CT01", null, null)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Vui lòng chọn tệp."));
        upload(citizen1, id, "CT01", "a.pdf", new byte[0])
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MSG-E008"))
                .andExpect(jsonPath("$.message").value("Vui lòng chọn tệp."));
    }

    @Test
    void UT_036_upload_wrong_type_or_fake_content_returns_400() throws Exception {
        String id = draft(citizen1, "TAM_TRU");
        Object[][] cases = {{"a.docx", PDF}, {"gia.pdf", PNG}, {"anh.png", PDF}};
        for (Object[] c : cases) {
            upload(citizen1, id, "CT01", (String) c[0], (byte[]) c[1])
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("MSG-E012"))
                    .andExpect(jsonPath("$.message").value("Chỉ chấp nhận tệp PDF, JPG, JPEG, PNG."));
        }
    }

    @Test
    void UT_037_upload_size_boundary_10mb() throws Exception {
        String id = draft(citizen1, "TAM_TRU");
        upload(citizen1, id, "CT01", "dung.pdf", pdfOfSize(10 * 1024 * 1024)).andExpect(status().isCreated());
        upload(citizen1, id, "CT01", "vuot.pdf", pdfOfSize(10 * 1024 * 1024 + 1))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MSG-E013"))
                .andExpect(jsonPath("$.message").value("Tệp không được vượt quá 10 MB."));
    }

    @Test
    void UT_038_upload_gplx_portrait_rules() throws Exception {
        String id = draft(citizen1, "GPLX");
        upload(citizen1, id, "ANH_CHAN_DUNG_3X4", "anh.pdf", PDF)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Chỉ chấp nhận tệp JPG, JPEG, PNG."));
        upload(citizen1, id, "ANH_CHAN_DUNG_3X4", "anh.png", pngOfSize(700 * 1024))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.contentType").value("image/png"));
        upload(citizen1, id, "ANH_CHAN_DUNG_3X4", "anh.png", pngOfSize(700 * 1024 + 1))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Tệp không được vượt quá 700 KB."));
    }

    @Test
    void UT_039_upload_to_submitted_or_others_application_rejected() throws Exception {
        String submitted = submittedTamTru(citizen1);
        upload(citizen1, submitted, "CT01", "a.pdf", PDF)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MSG-E011"));
        String others = draft(citizen2, "TAM_TRU");
        upload(citizen1, others, "CT01", "a.pdf", PDF)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("MSG-E010"));
    }

    @Test
    void UT_040_upload_storage_failure_returns_503_without_row() throws Exception {
        String id = draft(citizen1, "TAM_TRU");
        doThrow(new LuuTruException("S3 down", new RuntimeException("x")))
                .when(storage).put(anyString(), any(), anyString());
        upload(citizen1, id, "CT01", "a.pdf", PDF)
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("MSG-E999"))
                .andExpect(content().string(not(containsString("Exception"))));
        Integer rows = jdbc.queryForObject(
                "SELECT count(*) FROM TEP_HO_SO WHERE ID_HO_SO = ?::uuid", Integer.class, id);
        assertThat(rows).isZero();
    }

    @Test
    void UT_041_upload_uppercase_jpg_extension() throws Exception {
        String id = draft(citizen1, "TAM_TRU");
        String docId = read(upload(citizen1, id, "CT01", "anh.JPG", JPEG)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.contentType").value("image/jpeg"))).get("id").asString();
        verify(storage).put(eq("applications/" + id + "/" + docId + ".jpg"), any(), eq("image/jpeg"));
    }

    @Test
    void UT_042_delete_document_removes_row_and_object() throws Exception {
        String id = draft(citizen1, "TAM_TRU");
        String docId = uploadOk(citizen1, id, "CT01");
        mvc.perform(delete("/api/applications/{id}/documents/{docId}", id, docId).header("Authorization", citizen1))
                .andExpect(status().isNoContent());
        Integer rows = jdbc.queryForObject(
                "SELECT count(*) FROM TEP_HO_SO WHERE ID = ?::uuid", Integer.class, docId);
        assertThat(rows).isZero();
        verify(storage).delete("applications/" + id + "/" + docId + ".pdf");
    }

    @Test
    void UT_043_delete_document_of_other_application_returns_404() throws Exception {
        String a = draft(citizen1, "TAM_TRU");
        String b = draft(citizen1, "TAM_TRU");
        String docOfB = uploadOk(citizen1, b, "CT01");
        for (String docId : new String[] {docOfB, UUID.randomUUID().toString()}) {
            mvc.perform(delete("/api/applications/{id}/documents/{docId}", a, docId)
                            .header("Authorization", citizen1))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.message").value("Không tìm thấy tệp đính kèm."));
        }
    }

    @Test
    void UT_044_delete_document_submitted_or_storage_failure() throws Exception {
        String submitted = submittedTamTru(citizen1);
        String docOfSubmitted = jdbc.queryForObject(
                "SELECT ID::text FROM TEP_HO_SO WHERE ID_HO_SO = ?::uuid LIMIT 1",
                String.class, submitted);
        mvc.perform(delete("/api/applications/{id}/documents/{docId}", submitted, docOfSubmitted)
                        .header("Authorization", citizen1))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MSG-E011"));

        String id = draft(citizen1, "TAM_TRU");
        String docId = uploadOk(citizen1, id, "CT01");
        doThrow(new LuuTruException("S3 down", new RuntimeException("x"))).when(storage).delete(anyString());
        mvc.perform(delete("/api/applications/{id}/documents/{docId}", id, docId).header("Authorization", citizen1))
                .andExpect(status().isNoContent());
        Integer rows = jdbc.queryForObject(
                "SELECT count(*) FROM TEP_HO_SO WHERE ID = ?::uuid", Integer.class, docId);
        assertThat(rows).isZero();
    }

    @Test
    void UT_045_download_returns_bytes_and_safe_headers() throws Exception {
        String id = draft(citizen1, "TAM_TRU");
        String docId = read(upload(citizen1, id, "CT01", "Tờ khai CT01.pdf", PDF)
                .andExpect(status().isCreated())).get("id").asString();
        byte[] sample = "%PDF-1.4 noi dung".getBytes();
        when(storage.get(anyString())).thenReturn(sample);
        mvc.perform(get("/api/applications/{id}/documents/{docId}", id, docId).header("Authorization", citizen1))
                .andExpect(status().isOk())
                .andExpect(content().bytes(sample))
                .andExpect(header().string("Content-Type", "application/pdf"))
                .andExpect(header().string("Content-Disposition",
                        containsString("filename*=UTF-8''T%E1%BB%9D%20khai%20CT01.pdf")))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"));
    }

    @Test
    void UT_046_download_other_users_document_returns_404() throws Exception {
        String id = draft(citizen1, "TAM_TRU");
        String docId = uploadOk(citizen1, id, "CT01");
        mvc.perform(get("/api/applications/{id}/documents/{docId}", id, docId).header("Authorization", citizen2))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("MSG-E010"));
    }

    @Test
    void UT_047_submit_missing_required_documents_returns_400() throws Exception {
        String id = draft(citizen1, "TAM_TRU");
        uploadOk(citizen1, id, "CT01");
        submit(citizen1, id)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MSG-E015"))
                .andExpect(jsonPath("$.message").value("Hồ sơ còn thiếu giấy tờ bắt buộc."))
                .andExpect(jsonPath("$.fields.CHO_O_HOP_PHAP").value(
                        "Vui lòng đính kèm Giấy tờ chứng minh chỗ ở hợp pháp (hợp đồng thuê, giấy chứng nhận QSDĐ...)."))
                .andExpect(jsonPath("$.fields.CT01").doesNotExist())
                .andExpect(jsonPath("$.fields.Y_KIEN_GIAM_HO").doesNotExist());
        String st = jdbc.queryForObject("SELECT TRANG_THAI FROM HO_SO WHERE ID = ?::uuid", String.class, id);
        assertThat(st).isEqualTo("DRAFT");
    }

    @Test
    void UT_048_submit_complete_application() throws Exception {
        LocalDate today = LocalDate.now(VN);
        int days = procedures.findByCode("TAM_TRU").orElseThrow().getProcessingDays();
        String id = draft(citizen1, "TAM_TRU");
        uploadOk(citizen1, id, "CT01");
        uploadOk(citizen1, id, "CHO_O_HOP_PHAP");
        String day = today.toString().replace("-", "");
        submit(citizen1, id)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUBMITTED"))
                .andExpect(jsonPath("$.code").value(matchesPattern("^HS-" + day + "-\\d{6}$")))
                .andExpect(jsonPath("$.submittedAt").isNotEmpty())
                .andExpect(jsonPath("$.dueDate").value(
                        HanGiaiQuyetCalculator.addWorkingDays(today, days, Set.of()).toString()))
                .andExpect(jsonPath("$.events[-1].action").value("SUBMIT"))
                .andExpect(jsonPath("$.events[-1].fromStatus").value("DRAFT"))
                .andExpect(jsonPath("$.events[-1].toStatus").value("SUBMITTED"));
    }

    @Test
    void UT_049_submit_twice_returns_409() throws Exception {
        String id = submittedTamTru(citizen1);
        submit(citizen1, id)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MSG-E011"));
    }

    @Test
    void UT_050_codes_are_sequential_within_a_day() throws Exception {
        String a = draft(citizen1, "TAM_VANG");
        String b = draft(citizen1, "TAM_VANG");
        String codeA = read(submit(citizen1, a).andExpect(status().isOk())).get("code").asString();
        String codeB = read(submit(citizen1, b).andExpect(status().isOk())).get("code").asString();
        int noA = Integer.parseInt(codeA.substring(codeA.lastIndexOf('-') + 1));
        int noB = Integer.parseInt(codeB.substring(codeB.lastIndexOf('-') + 1));
        assertThat(noB).isEqualTo(noA + 1);
    }

    @Test
    void UT_051_submit_procedure_without_documents() throws Exception {
        LocalDate today = LocalDate.now(VN);
        int days = procedures.findByCode("TAM_VANG").orElseThrow().getProcessingDays();
        String id = draft(citizen1, "TAM_VANG");
        submit(citizen1, id)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUBMITTED"))
                .andExpect(jsonPath("$.dueDate").value(
                        HanGiaiQuyetCalculator.addWorkingDays(today, days, Set.of()).toString()));
    }

    @Test
    void UT_053_logs_do_not_contain_form_data(CapturedOutput output) throws Exception {
        String id = read(create(citizen1, "{\"procedureCode\":\"TAM_VANG\",\"formData\":{\"soDdcn\":\"001090000001\"}}")
                .andExpect(status().isCreated())).get("id").asString();
        mvc.perform(put("/api/applications/{id}", id).header("Authorization", citizen1)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"formData\":{\"soDdcn\":\"001090000001\"}}"))
                .andExpect(status().isOk());
        submit(citizen1, id).andExpect(status().isOk());
        assertThat(output.getOut()).contains("application.submitted").doesNotContain("001090000001");
    }

    @Test
    void UT_054_list_is_paged_newest_first_and_only_mine() throws Exception {
        String mine1 = draft(citizen2, "TAM_TRU");
        String mine2 = draft(citizen2, "TAM_TRU");
        String mine3 = draft(citizen2, "TAM_TRU");
        draft(citizen1, "TAM_TRU");
        JsonNode page0 = read(mvc.perform(get("/api/applications").param("size", "2").header("Authorization", citizen2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(2)))
                .andExpect(jsonPath("$.totalItems", greaterThanOrEqualTo(3)))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(2)));
        assertThat(page0.get("items").get(0).get("id").asString()).isEqualTo(mine3);
        assertThat(page0.get("items").get(1).get("id").asString()).isEqualTo(mine2);
        JsonNode page1 = read(mvc.perform(get("/api/applications").param("page", "1").param("size", "2")
                        .header("Authorization", citizen2))
                .andExpect(status().isOk()));
        assertThat(page1.get("items").get(0).get("id").asString()).isEqualTo(mine1);
        Integer othersRows = jdbc.queryForObject(
                "SELECT count(*) FROM HO_SO WHERE ID_NGUOI_NOP <> 'b3784f18-e38a-4d7a-8720-b36fe756a45e'::uuid "
                        + "AND ID::text IN (?, ?)", Integer.class,
                page0.get("items").get(0).get("id").asString(), page0.get("items").get(1).get("id").asString());
        assertThat(othersRows).isZero();
    }

    @Test
    void UT_055_list_filters() throws Exception {
        String submitted = draft(citizen2, "TAM_VANG");
        String code = read(submit(citizen2, submitted).andExpect(status().isOk())).get("code").asString();
        String draftTamTru = draft(citizen2, "TAM_TRU");

        JsonNode bySubmitted = read(mvc.perform(get("/api/applications").param("status", "SUBMITTED")
                .header("Authorization", citizen2)).andExpect(status().isOk()));
        bySubmitted.get("items").forEach(i -> assertThat(i.get("status").asString()).isEqualTo("SUBMITTED"));

        JsonNode byProc = read(mvc.perform(get("/api/applications").param("procedureCode", "TAM_TRU")
                .param("status", "DRAFT").header("Authorization", citizen2)).andExpect(status().isOk()));
        assertThat(byProc.get("items").get(0).get("id").asString()).isEqualTo(draftTamTru);
        byProc.get("items").forEach(i -> assertThat(i.get("procedureCode").asString()).isEqualTo("TAM_TRU"));

        mvc.perform(get("/api/applications").param("code", code).header("Authorization", citizen2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].id").value(submitted));
    }

    @Test
    void UT_056_list_invalid_params_returns_400() throws Exception {
        mvc.perform(get("/api/applications").param("status", "ABC").param("page", "-1").param("size", "101")
                        .header("Authorization", citizen2))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MSG-E006"))
                .andExpect(jsonPath("$.fields.status").exists())
                .andExpect(jsonPath("$.fields.page").exists())
                .andExpect(jsonPath("$.fields.size").exists());
    }

    @Test
    void UT_057_detail_contains_schema_documents_and_history() throws Exception {
        String id = submittedTamTru(citizen1);
        mvc.perform(get("/api/applications/{id}", id).header("Authorization", citizen1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.procedureCode").value("TAM_TRU"))
                .andExpect(jsonPath("$.formSchema.components").isArray())
                .andExpect(jsonPath("$.requiredDocuments", hasSize(3)))
                .andExpect(jsonPath("$.documents", hasSize(2)))
                .andExpect(jsonPath("$.documents[0].docCode").value("CT01"))
                .andExpect(jsonPath("$.documents[1].docCode").value("CHO_O_HOP_PHAP"))
                .andExpect(jsonPath("$.events", hasSize(2)))
                .andExpect(jsonPath("$.events[0].action").value("CREATE"))
                .andExpect(jsonPath("$.events[1].action").value("SUBMIT"))
                .andExpect(jsonPath("$.events[0].actorName").value("Nguyễn Văn An"));
    }

    @Test
    void UT_058_detail_of_other_user_or_unknown_returns_404() throws Exception {
        String id = draft(citizen1, "TAM_TRU");
        for (String target : new String[] {id, UUID.randomUUID().toString()}) {
            mvc.perform(get("/api/applications/{id}", target).header("Authorization", citizen2))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("MSG-E010"));
        }
    }

    @Test
    void UT_065_create_overwrites_prefilled_fields() throws Exception {
        JsonNode res = read(create(citizen1, "{\"procedureCode\":\"TAM_TRU\",\"formData\":{\"doiTuongKhai\":\"CHINH_CHU\","
                + "\"hoTen\":\"Người Khác\",\"soDinhDanh\":\"001099999999\"}}").andExpect(status().isCreated()));
        assertThat(res.get("formData").get("hoTen").asString()).isEqualTo("Nguyễn Văn An");
        assertThat(res.get("formData").get("soDinhDanh").asString()).isEqualTo("001090000001");
    }

    @Test
    void UT_066_update_on_behalf_keeps_entered_values() throws Exception {
        String id = draft(citizen1, "TAM_TRU");
        mvc.perform(put("/api/applications/{id}", id).header("Authorization", citizen1)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"formData\":{\"doiTuongKhai\":\"KHAI_HO\","
                                + "\"hoTen\":\"Lê Văn Khai\",\"soDinhDanh\":\"001099999999\"}}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.formData.hoTen").value("Lê Văn Khai"))
                .andExpect(jsonPath("$.formData.soDinhDanh").value("001099999999"));
    }

    @Test
    void UT_067_submit_relocks_with_latest_registry_data() throws Exception {
        String id = draft(citizen2, "TAM_VANG");
        jdbc.update("UPDATE HO_SO SET DU_LIEU_TO_KHAI = '{\"hoTen\":\"Sai Tên\",\"loaiNoiCuTru\":\"TAM_TRU\"}'::jsonb "
                + "WHERE ID = ?::uuid", id);
        submit(citizen2, id).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("SUBMITTED"));
        JsonNode data = json.readTree(jdbc.queryForObject(
                "SELECT DU_LIEU_TO_KHAI::text FROM HO_SO WHERE ID = ?::uuid", String.class, id));
        assertThat(data.get("hoTen").asString()).isEqualTo("Trần Thị Bình");
        assertThat(data.get("tinhCuTru").asInt()).isEqualTo(1);
        assertThat(data.get("xaCuTru").asInt()).isEqualTo(8);
        assertThat(data.get("diaChiCuTru").asString()).isEqualTo("Số 7 phố Đội Cấn");
    }

    @Test
    void UT_068_account_without_registry_keeps_entered_values() throws Exception {
        String token = TestAccounts.registerActive(mvc, json, jdbc, "079199005678");
        String id = read(create(token, "{\"procedureCode\":\"GPLX\",\"formData\":{\"hoTen\":\"Tự Nhập\"}}")
                .andExpect(status().isCreated()).andExpect(jsonPath("$.formData.hoTen").value("Tự Nhập"))).get("id").asString();
        mvc.perform(put("/api/applications/{id}", id).header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"formData\":{\"hoTen\":\"Tự Nhập\"}}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.formData.hoTen").value("Tự Nhập"));
    }

    @Test
    void UT_109_unlocked_contact_field_preserves_user_edit_while_locked_fields_overwrite() throws Exception {
        String id = draft(citizen1, "TAM_TRU");
        mvc.perform(put("/api/applications/{id}", id).header("Authorization", citizen1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"formData\":{\"doiTuongKhai\":\"CHINH_CHU\",\"sdtLienHe\":\"0988888888\",\"hoTen\":\"Người Khác\"}}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.formData.sdtLienHe").value("0988888888"))
                .andExpect(jsonPath("$.formData.hoTen").value("Nguyễn Văn An"));
    }

    @Test
    void UT_117_locked_gplx_fields_fall_back_to_own_license_when_selected_number_is_not_owned() throws Exception {
        String id = draft(citizen1, "GPLX");
        mvc.perform(put("/api/applications/{id}", id).header("Authorization", citizen1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"formData\":{\"soGplx\":\"012065000005\",\"hangGplx\":\"DE\"}}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.formData.soGplx").value("012090000001"))
                .andExpect(jsonPath("$.formData.hangGplx").value("B"));
    }

    @Test
    void UT_118_need_supplement_can_update_and_resubmit_keeping_same_code() throws Exception {
        String id = draft(citizen2, "TAM_VANG");
        JsonNode submitted = read(submit(citizen2, id).andExpect(status().isOk()));
        String originalCode = submitted.get("code").asString();

        jdbc.update("UPDATE HO_SO SET TRANG_THAI = 'NEED_SUPPLEMENT', GHI_CHU_CAN_BO = 'Vui lòng bổ sung lý do tạm vắng' WHERE ID = ?::uuid", id);

        mvc.perform(get("/api/applications/{id}", id).header("Authorization", citizen2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("NEED_SUPPLEMENT"))
                .andExpect(jsonPath("$.officerNote").value("Vui lòng bổ sung lý do tạm vắng"));

        mvc.perform(put("/api/applications/{id}", id).header("Authorization", citizen2)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"formData\":{\"lyDoTamVang\":\"Đi công tác 2 tuần\"}}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.formData.lyDoTamVang").value("Đi công tác 2 tuần"));

        JsonNode resubmitted = read(submit(citizen2, id).andExpect(status().isOk()));
        assertThat(resubmitted.get("status").asString()).isEqualTo("SUBMITTED");
        assertThat(resubmitted.get("code").asString()).isEqualTo(originalCode);
    }
}
