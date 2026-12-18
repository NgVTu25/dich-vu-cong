/*
 * DD-API-OFF-005, 006 v0.2, 007 – duyệt tài khoản người dân (UT-096..UT-105). UT-106 ở citizen-api
 * XacThucControllerTest.
 */
package vn.tthc.officer.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import vn.tthc.officer.test.Fixtures;
import vn.tthc.officer.test.PostgresTestcontainer;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestcontainer.class)
@ActiveProfiles("test")
class TaiKhoanCongDanApiTest {

    static final String REG_ID = "079199200001";

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;

    String officer;

    @BeforeEach
    void setUp() throws Exception {
        Fixtures.clean(jdbc);
        jdbc.update("DELETE FROM THANH_VIEN_HO WHERE SO_CCCD IN (?, '079199200004')", REG_ID);
        jdbc.update("DELETE FROM CONG_DAN WHERE SO_CCCD IN (?, '079199200004')", REG_ID);
        officer = Fixtures.officerToken(mvc, json);
    }

    @AfterEach
    void tearDown() {
        Fixtures.clean(jdbc);
        jdbc.update("DELETE FROM THANH_VIEN_HO WHERE SO_CCCD IN (?, '079199200004')", REG_ID);
        jdbc.update("DELETE FROM CONG_DAN WHERE SO_CCCD IN (?, '079199200004')", REG_ID);
    }

    void insertRegistry() {
        jdbc.update("""
                INSERT INTO CONG_DAN (SO_CCCD, HO_TEN, NGAY_SINH, GIOI_TINH, MA_TINH_HIEN_TAI,
                    TEN_TINH_HIEN_TAI, MA_XA_HIEN_TAI, TEN_XA_HIEN_TAI, DIA_CHI_HIEN_TAI,
                    EMAIL, NGUOI_TAO, NGUOI_SUA)
                VALUES (?, 'Trần Thị Bình', '1994-11-02', 'NU', 1, 'Thành phố Hà Nội', 8, 'Phường Ngọc Hà',
                        'Số 7 phố Đội Cấn', 'khac@example.com',
                        '251443e3-c1c9-439a-9581-b21f6bfdaf10', '251443e3-c1c9-439a-9581-b21f6bfdaf10')""", REG_ID);
        jdbc.update("""
                INSERT INTO THANH_VIEN_HO (ID, ID_HO_GIA_DINH, SO_CCCD, QUAN_HE_VOI_CHU_HO, NGAY_VAO_HO,
                    DANG_CU_TRU, NGUOI_TAO, NGUOI_SUA)
                VALUES (gen_random_uuid(), '22222222-2222-4222-8222-000000000002', ?, 'CON', '2020-01-01', TRUE,
                        '251443e3-c1c9-439a-9581-b21f6bfdaf10', '251443e3-c1c9-439a-9581-b21f6bfdaf10')""", REG_ID);
    }

    JsonNode getJson(String url, Object... vars) throws Exception {
        return json.readTree(mvc.perform(get(url, vars).header("Authorization", officer))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
    }

    ResultActions review(Object id, String body) throws Exception {
        return mvc.perform(post("/api/citizen-accounts/{id}/review", id).header("Authorization", officer)
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    static List<String> names(JsonNode items) {
        List<String> out = new ArrayList<>();
        items.forEach(i -> out.add(i.get("fullName").asString()));
        return out;
    }

    @Test
    void UT_096_pending_accounts_oldest_first() throws Exception {
        insertRegistry();
        UUID a = Fixtures.citizenAccount(jdbc, REG_ID, "Người A", "PENDING", Instant.parse("2026-12-16T01:00:00Z"));
        UUID b = Fixtures.citizenAccount(jdbc, "079199200002", "Người B", "PENDING", Instant.parse("2026-12-16T02:00:00Z"));
        JsonNode items = getJson("/api/citizen-accounts").get("items");
        assertThat(items).hasSize(2);
        assertThat(items.get(0).get("id").asString()).isEqualTo(a.toString());
        assertThat(items.get(1).get("id").asString()).isEqualTo(b.toString());
        assertThat(items.get(0).get("inRegistry").asBoolean()).isTrue();
        assertThat(items.get(1).get("inRegistry").asBoolean()).isFalse();
    }

    @Test
    void UT_097_filter_active() throws Exception {
        JsonNode res = json.readTree(mvc.perform(get("/api/citizen-accounts").header("Authorization", officer)
                .param("status", "ACTIVE")).andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertThat(names(res.get("items"))).contains("Nguyễn Văn An", "Trần Thị Bình").doesNotContain("Lê Văn Cường");
    }

    @Test
    void UT_098_invalid_params_and_auth() throws Exception {
        mvc.perform(get("/api/citizen-accounts").header("Authorization", officer).param("status", "X").param("size", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MSG-E006"))
                .andExpect(jsonPath("$.fields.status").exists())
                .andExpect(jsonPath("$.fields.size").exists());
        mvc.perform(get("/api/citizen-accounts")).andExpect(status().isUnauthorized());
    }

    @Test
    void UT_099_detail_with_registry_and_comparison() throws Exception {
        insertRegistry();
        UUID id = Fixtures.citizenAccount(jdbc, REG_ID, "Trần Thị Bình", "PENDING", Instant.now());
        JsonNode res = getJson("/api/citizen-accounts/{id}", id);
        assertThat(res.get("account").get("status").asString()).isEqualTo("PENDING");
        JsonNode reg = res.get("registry");
        assertThat(reg.get("fullName").asString()).isEqualTo("Trần Thị Bình");
        assertThat(reg.get("householdHeadName").asString()).isEqualTo("Trần Văn Bảo");
        assertThat(reg.get("relationToHead").asString()).isEqualTo("CON");
        List<String> results = new ArrayList<>();
        List<String> keys = new ArrayList<>();
        res.get("items").forEach(i -> { keys.add(i.get("key").asString()); results.add(i.get("result").asString()); });
        assertThat(keys).containsExactly("fullName", "phone", "email", "provinceCode", "wardCode", "addressDetail");
        assertThat(results).containsExactly("MATCH", "MISMATCH", "MISMATCH", "MATCH", "MATCH", "MATCH");
        assertThat(res.get("items").get(4).get("registry").asString()).isEqualTo("8 – Phường Ngọc Hà");
    }

    @Test
    void UT_100_detail_without_registry() throws Exception {
        UUID id = Fixtures.citizenAccount(jdbc, "079199200003", "Người C", "PENDING", Instant.now());
        JsonNode res = getJson("/api/citizen-accounts/{id}", id);
        assertThat(res.get("registry").isNull()).isTrue();
        res.get("items").forEach(i -> assertThat(i.get("result").asString()).isEqualTo("NOT_FOUND"));
    }

    @Test
    void UT_101_detail_not_found() throws Exception {
        String canbo = jdbc.queryForObject("SELECT ID::text FROM NGUOI_DUNG WHERE TEN_DANG_NHAP = 'canbo1'", String.class);
        for (String id : new String[] {"abc", canbo, UUID.randomUUID().toString()}) {
            mvc.perform(get("/api/citizen-accounts/{id}", id).header("Authorization", officer))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("MSG-E010"))
                    .andExpect(jsonPath("$.message").value("Không tìm thấy tài khoản."));
        }
    }

    void insertFullMatchingRegistry(String citizenId, String fullName, String phone) {
        jdbc.update("""
                INSERT INTO CONG_DAN (SO_CCCD, HO_TEN, NGAY_SINH, GIOI_TINH, SO_DIEN_THOAI,
                    NGUOI_TAO, NGUOI_SUA)
                VALUES (?, ?, '1994-11-02', 'NU', ?,
                        '251443e3-c1c9-439a-9581-b21f6bfdaf10', '251443e3-c1c9-439a-9581-b21f6bfdaf10')""",
                citizenId, fullName, phone);
    }

    @Test
    void UT_102_approve() throws Exception {
        insertFullMatchingRegistry("079199200004", "Người D", "0912345678");
        UUID id = Fixtures.citizenAccount(jdbc, "079199200004", "Người D", "PENDING", Instant.now());
        review(id, "{\"decision\":\"APPROVE\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.account.status").value("ACTIVE"))
                .andExpect(jsonPath("$.account.reviewedByName").value("Lê Văn Cường"))
                .andExpect(jsonPath("$.account.reviewedAt").isNotEmpty());
    }

    @Test
    void UT_103_reject_with_trimmed_note() throws Exception {
        UUID id = Fixtures.citizenAccount(jdbc, "079199200005", "Người E", "PENDING", Instant.now());
        review(id, "{\"decision\":\"REJECT\",\"note\":\" Sai số CCCD \"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.account.status").value("REJECTED"))
                .andExpect(jsonPath("$.account.reviewNote").value("Sai số CCCD"));
    }

    @Test
    void UT_104_invalid_body() throws Exception {
        UUID id = Fixtures.citizenAccount(jdbc, "079199200006", "Người F", "PENDING", Instant.now());
        review(id, "{}").andExpect(status().isBadRequest()).andExpect(jsonPath("$.fields.decision").exists());
        review(id, "{\"decision\":\"X\"}").andExpect(status().isBadRequest()).andExpect(jsonPath("$.fields.decision").exists());
        review(id, "{\"decision\":\"REJECT\"}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MSG-E006"))
                .andExpect(jsonPath("$.fields.note").value("Vui lòng nhập Lý do từ chối."));
        review(id, "{\"decision\":\"REJECT\",\"note\":\"" + "a".repeat(501) + "\"}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.note").value("Lý do không được vượt quá 500 ký tự."));
        String st = jdbc.queryForObject("SELECT TRANG_THAI FROM NGUOI_DUNG WHERE ID = ?", String.class, id);
        assertThat(st).isEqualTo("PENDING");
    }

    @Test
    void UT_105_conflict_and_not_found() throws Exception {
        UUID id = Fixtures.citizenAccount(jdbc, "079199200007", "Người G", "ACTIVE", Instant.now());
        review(id, "{\"decision\":\"APPROVE\"}").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MSG-E019"))
                .andExpect(jsonPath("$.message").value("Tài khoản không ở trạng thái chờ duyệt."));
        String canbo = jdbc.queryForObject("SELECT ID::text FROM NGUOI_DUNG WHERE TEN_DANG_NHAP = 'canbo1'", String.class);
        review(canbo, "{\"decision\":\"APPROVE\"}").andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("MSG-E010"));
        review(UUID.randomUUID(), "{\"decision\":\"APPROVE\"}").andExpect(status().isNotFound());
    }

    @Test
    void UT_141_approve_blocks_when_missing_registry_or_mismatch() throws Exception {
        UUID noReg = Fixtures.citizenAccount(jdbc, "079199200008", "Không Tồn Tại", "PENDING", Instant.now());
        review(noReg, "{\"decision\":\"APPROVE\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MSG-E021"));

        insertRegistry();
        UUID mismatch = Fixtures.citizenAccount(jdbc, REG_ID, "Trần Thị Sai", "PENDING", Instant.now());
        review(mismatch, "{\"decision\":\"APPROVE\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MSG-E021"))
                .andExpect(jsonPath("$.message").value(
                        "Không thể phê duyệt do thông tin cơ bản không khớp dữ liệu dân cư: Họ và tên, Số điện thoại."));

        assertThat(jdbc.queryForObject("SELECT TRANG_THAI FROM NGUOI_DUNG WHERE ID = ?", String.class, mismatch))
                .isEqualTo("PENDING");
    }

    @Test
    void UT_142_auto_reject_mismatch_accounts() throws Exception {
        insertFullMatchingRegistry("079199200004", "Người Khớp", "0912345678");
        insertRegistry();
        UUID good = Fixtures.citizenAccount(jdbc, "079199200004", "Người Khớp", "PENDING", Instant.now());
        UUID badPhone = Fixtures.citizenAccount(jdbc, REG_ID, "Trần Thị Bình", "PENDING", Instant.now());
        UUID missingReg = Fixtures.citizenAccount(jdbc, "079199200009", "Chưa Có", "PENDING", Instant.now());
        UUID alreadyActive = Fixtures.citizenAccount(jdbc, "079199200010", "Đã Duyệt", "ACTIVE", Instant.now());

        JsonNode res = json.readTree(mvc.perform(post("/api/citizen-accounts/auto-reject-mismatch")
                        .header("Authorization", officer))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());

        assertThat(res.get("checkedCount").asInt()).isEqualTo(3);
        assertThat(res.get("rejectedCount").asInt()).isEqualTo(2);
        List<String> rejectedIds = new ArrayList<>();
        res.get("rejectedCitizenIds").forEach(n -> rejectedIds.add(n.asString()));
        assertThat(rejectedIds).containsExactlyInAnyOrder(REG_ID, "079199200009");

        assertThat(jdbc.queryForObject("SELECT TRANG_THAI FROM NGUOI_DUNG WHERE ID = ?", String.class, good))
                .isEqualTo("PENDING");
        assertThat(jdbc.queryForObject("SELECT TRANG_THAI FROM NGUOI_DUNG WHERE ID = ?", String.class, alreadyActive))
                .isEqualTo("ACTIVE");

        JsonNode badDetail = getJson("/api/citizen-accounts/{id}", badPhone);
        assertThat(badDetail.get("account").get("status").asString()).isEqualTo("REJECTED");
        assertThat(badDetail.get("account").get("reviewedByName").asString()).isEqualTo("Lê Văn Cường");
        assertThat(badDetail.get("account").get("reviewNote").asString()).contains("Số điện thoại");
    }

    @Test
    void UT_143_account_detail_reports_basic_info_match() throws Exception {
        insertFullMatchingRegistry("079199200004", "Người D", "0912345678");
        UUID okId = Fixtures.citizenAccount(jdbc, "079199200004", "Người D", "PENDING", Instant.now());
        JsonNode okRes = getJson("/api/citizen-accounts/{id}", okId);
        assertThat(okRes.get("basicInfoMatched").asBoolean()).isTrue();
        assertThat(okRes.get("basicInfoMismatches")).isEmpty();

        insertRegistry();
        UUID badId = Fixtures.citizenAccount(jdbc, REG_ID, "Trần Thị Bình", "PENDING", Instant.now());
        JsonNode badRes = getJson("/api/citizen-accounts/{id}", badId);
        assertThat(badRes.get("basicInfoMatched").asBoolean()).isFalse();
        assertThat(badRes.get("basicInfoMismatches").get(0).asString()).isEqualTo("Số điện thoại");
    }
}
