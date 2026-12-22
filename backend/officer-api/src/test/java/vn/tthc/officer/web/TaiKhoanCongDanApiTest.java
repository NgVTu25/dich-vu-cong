/** Kiểm thử tích hợp API duyệt tài khoản người dân trên officer-api (API-OFF-005, 006, 007, 011). */
package vn.tthc.officer.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Timestamp;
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
import vn.tthc.officer.repo.NguoiDungRepository;
import vn.tthc.officer.security.JwtService;
import vn.tthc.officer.test.PostgresTestcontainer;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestcontainer.class)
@ActiveProfiles("test")
class TaiKhoanCongDanApiTest {

    static final String REG_ID = "079199200001";
    static final String SYSTEM_USER = "251443e3-c1c9-439a-9581-b21f6bfdaf10";
    static final String HK_002 = "22222222-2222-4222-8222-000000000002";
    static final String TT_001 = "22222222-2222-4222-8222-000000000003";

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;
    @Autowired JwtService jwt;
    @Autowired NguoiDungRepository users;

    String officer;

    @BeforeEach
    void setUp() throws Exception {
        clean();
        officer = officerToken();
    }

    @AfterEach
    void tearDown() {
        clean();
    }

    void clean() {
        jdbc.update("DELETE FROM NGUOI_DUNG WHERE VAI_TRO = 'CITIZEN' "
                + "AND TEN_DANG_NHAP NOT IN ('001090000001', '001090000002')");
        jdbc.update("DELETE FROM THANH_VIEN_HO WHERE SO_CCCD LIKE '0791992%'");
        jdbc.update("DELETE FROM CONG_DAN WHERE SO_CCCD LIKE '0791992%'");
    }

    String officerToken() throws Exception {
        String body = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"canbo1\",\"password\":\"Canbo@123\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return "Bearer " + json.readTree(body).get("accessToken").asString();
    }

    String citizenToken() {
        return "Bearer " + jwt.issue(users.findByTenDangNhap("001090000001").orElseThrow()).value();
    }

    UUID citizenAccount(String citizenId, String fullName, String status, Instant createdAt) {
        return citizenAccount(citizenId, citizenId, fullName, status, createdAt);
    }

    UUID citizenAccount(String username, String citizenId, String fullName, String status, Instant createdAt) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO NGUOI_DUNG (ID, TEN_DANG_NHAP, MAT_KHAU_BAM, HO_TEN, VAI_TRO, SO_CCCD, EMAIL, SO_DIEN_THOAI,
                                        MA_TINH, TEN_TINH, MA_XA, TEN_XA, DIA_CHI_CHI_TIET,
                                        NGAY_TAO, NGUOI_TAO, NGAY_SUA, NGUOI_SUA, TRANG_THAI)
                VALUES (?, ?, '$2a$10$Z0PsTisNQNcm5q8aqauMve8i3W1xeYiwGzYLzuCBHbOwgMBVOvGbu', ?, 'CITIZEN', ?, ?,
                        '0912345678', 1, 'Thành phố Hà Nội', 8, 'Phường Ngọc Hà', 'Số 7 phố Đội Cấn', ?, ?, ?, ?, ?)""",
                id, username, fullName, citizenId, username + "@example.com",
                Timestamp.from(createdAt), id, Timestamp.from(createdAt), id, status);
        return id;
    }

    void insertRegistry() {
        jdbc.update("""
                INSERT INTO CONG_DAN (SO_CCCD, HO_TEN, NGAY_SINH, GIOI_TINH, SO_DIEN_THOAI, MA_TINH_HIEN_TAI,
                    TEN_TINH_HIEN_TAI, MA_XA_HIEN_TAI, TEN_XA_HIEN_TAI, DIA_CHI_HIEN_TAI,
                    EMAIL, NGUOI_TAO, NGUOI_SUA)
                VALUES (?, 'Trần Thị Bình', '1994-11-02', 'NU', '0999999999', 1, 'Thành phố Hà Nội', 8, 'Phường Ngọc Hà',
                        'Số 7 phố Đội Cấn', 'khac@example.com', ?, ?)""",
                REG_ID, UUID.fromString(SYSTEM_USER), UUID.fromString(SYSTEM_USER));
        jdbc.update("""
                INSERT INTO THANH_VIEN_HO (ID, ID_HO_GIA_DINH, SO_CCCD, QUAN_HE_VOI_CHU_HO, NGAY_VAO_HO,
                    DANG_CU_TRU, NGUOI_TAO, NGUOI_SUA)
                VALUES (gen_random_uuid(), ?, ?, 'CON', '2020-01-01', TRUE, ?, ?)""",
                UUID.fromString(HK_002), REG_ID, UUID.fromString(SYSTEM_USER), UUID.fromString(SYSTEM_USER));
    }

    void insertFullMatchingRegistry(String citizenId, String fullName, String phone) {
        jdbc.update("""
                INSERT INTO CONG_DAN (SO_CCCD, HO_TEN, NGAY_SINH, GIOI_TINH, SO_DIEN_THOAI,
                    NGUOI_TAO, NGUOI_SUA)
                VALUES (?, ?, '1994-11-02', 'NU', ?, ?, ?)""",
                citizenId, fullName, phone, UUID.fromString(SYSTEM_USER), UUID.fromString(SYSTEM_USER));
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
        UUID a = citizenAccount(REG_ID, "Người A", "PENDING", Instant.parse("2026-12-16T01:00:00Z"));
        UUID b = citizenAccount("079199200002", "Người B", "PENDING", Instant.parse("2026-12-16T02:00:00Z"));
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
        UUID id = citizenAccount(REG_ID, "Trần Thị Bình", "PENDING", Instant.now());
        JsonNode res = getJson("/api/citizen-accounts/{id}", id);
        assertThat(res.get("account").get("status").asString()).isEqualTo("PENDING");
        JsonNode reg = res.get("registry");
        assertThat(reg.get("fullName").asString()).isEqualTo("Trần Thị Bình");
        assertThat(reg.get("householdHeadName").asString()).isEqualTo("Trần Văn Bảo");
        assertThat(reg.get("relationToHead").asString()).isEqualTo("CON");
        List<String> keys = new ArrayList<>();
        List<String> results = new ArrayList<>();
        res.get("items").forEach(i -> {
            keys.add(i.get("key").asString());
            results.add(i.get("result").asString());
        });
        assertThat(keys).containsExactly("fullName", "phone", "email", "provinceCode", "wardCode", "addressDetail");
        assertThat(results).containsExactly("MATCH", "MISMATCH", "MISMATCH", "MATCH", "MATCH", "MATCH");
        assertThat(res.get("items").get(4).get("registry").asString()).isEqualTo("8 – Phường Ngọc Hà");
    }

    @Test
    void UT_100_detail_without_registry() throws Exception {
        UUID id = citizenAccount("079199200003", "Người C", "PENDING", Instant.now());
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

    @Test
    void UT_102_approve() throws Exception {
        insertFullMatchingRegistry("079199200004", "Người D", "0912345678");
        UUID id = citizenAccount("079199200004", "Người D", "PENDING", Instant.now());
        review(id, "{\"decision\":\"APPROVE\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.account.status").value("ACTIVE"))
                .andExpect(jsonPath("$.account.reviewedByName").value("Lê Văn Cường"))
                .andExpect(jsonPath("$.account.reviewedAt").isNotEmpty());
    }

    @Test
    void UT_103_reject_with_trimmed_note() throws Exception {
        UUID id = citizenAccount("079199200005", "Người E", "PENDING", Instant.now());
        review(id, "{\"decision\":\"REJECT\",\"note\":\" Sai số CCCD \"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.account.status").value("REJECTED"))
                .andExpect(jsonPath("$.account.reviewNote").value("Sai số CCCD"));
    }

    @Test
    void UT_104_invalid_body() throws Exception {
        UUID id = citizenAccount("079199200006", "Người F", "PENDING", Instant.now());
        review(id, "{}").andExpect(status().isBadRequest()).andExpect(jsonPath("$.fields.decision").exists());
        review(id, "{\"decision\":\"X\"}").andExpect(status().isBadRequest()).andExpect(jsonPath("$.fields.decision").exists());
        review(id, "{\"decision\":\"REJECT\"}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MSG-E006"))
                .andExpect(jsonPath("$.fields.note").value("Vui lòng nhập Lý do từ chối."));
        review(id, "{\"decision\":\"REJECT\",\"note\":\"" + "a".repeat(501) + "\"}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.note").value("Lý do không được vượt quá 500 ký tự."));
        review(id, "{malformed").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MSG-E006"));
        mvc.perform(post("/api/citizen-accounts/{id}/review", id).header("Authorization", officer)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MSG-E006"));
        String st = jdbc.queryForObject("SELECT TRANG_THAI FROM NGUOI_DUNG WHERE ID = ?", String.class, id);
        assertThat(st).isEqualTo("PENDING");
    }

    @Test
    void UT_105_conflict_and_not_found() throws Exception {
        UUID id = citizenAccount("079199200007", "Người G", "ACTIVE", Instant.now());
        review(id, "{\"decision\":\"APPROVE\"}").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MSG-E019"))
                .andExpect(jsonPath("$.message").value("Tài khoản không ở trạng thái chờ duyệt."));
        review(id, "{\"decision\":\"REJECT\",\"note\":\"Trễ\"}").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MSG-E019"));
        assertThat(jdbc.queryForObject("SELECT TRANG_THAI FROM NGUOI_DUNG WHERE ID = ?", String.class, id))
                .isEqualTo("ACTIVE");
        String canbo = jdbc.queryForObject("SELECT ID::text FROM NGUOI_DUNG WHERE TEN_DANG_NHAP = 'canbo1'", String.class);
        review(canbo, "{\"decision\":\"APPROVE\"}").andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("MSG-E010"));
        review(UUID.randomUUID(), "{\"decision\":\"APPROVE\"}").andExpect(status().isNotFound());
    }

    @Test
    void UT_141_approve_blocks_when_missing_registry_or_mismatch() throws Exception {
        UUID noReg = citizenAccount("079199200008", "Không Tồn Tại", "PENDING", Instant.now());
        review(noReg, "{\"decision\":\"APPROVE\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MSG-E021"));

        insertRegistry();
        UUID mismatch = citizenAccount(REG_ID, "Trần Thị Sai", "PENDING", Instant.now());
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
        UUID good = citizenAccount("079199200004", "Người Khớp", "PENDING", Instant.now());
        UUID badPhone = citizenAccount(REG_ID, "Trần Thị Bình", "PENDING", Instant.now());
        UUID missingReg = citizenAccount("079199200009", "Chưa Có", "PENDING", Instant.now());
        UUID alreadyActive = citizenAccount("079199200010", "Đã Duyệt", "ACTIVE", Instant.now());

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
        UUID okId = citizenAccount("079199200004", "Người D", "PENDING", Instant.now());
        JsonNode okRes = getJson("/api/citizen-accounts/{id}", okId);
        assertThat(okRes.get("basicInfoMatched").asBoolean()).isTrue();
        assertThat(okRes.get("basicInfoMismatches")).isEmpty();

        insertRegistry();
        UUID badId = citizenAccount(REG_ID, "Trần Thị Bình", "PENDING", Instant.now());
        JsonNode badRes = getJson("/api/citizen-accounts/{id}", badId);
        assertThat(badRes.get("basicInfoMatched").asBoolean()).isFalse();
        assertThat(badRes.get("basicInfoMismatches").get(0).asString()).isEqualTo("Số điện thoại");
    }

    @Test
    void detail_matches_both_vietnamese_tone_placements() throws Exception {
        insertFullMatchingRegistry("079199200013", "Nguyễn Thị Hòa", "0912345678");
        UUID id = citizenAccount("079199200013", "NGUYỄN THỊ HOÀ", "PENDING", Instant.now());
        assertThat(getJson("/api/citizen-accounts/{id}", id).get("basicInfoMatched").asBoolean()).isTrue();

        insertFullMatchingRegistry("079199200014", "Nguyễn Thị Hoa", "0912345678");
        UUID other = citizenAccount("079199200014", "Nguyễn Thị Hoà", "PENDING", Instant.now());
        assertThat(getJson("/api/citizen-accounts/{id}", other).get("basicInfoMatched").asBoolean()).isFalse();
    }

    @Test
    void detail_with_null_citizen_id_returns_null_registry_and_not_matched() throws Exception {
        UUID id = citizenAccount("no-cccd-user", null, "Không Có CCCD", "PENDING", Instant.now());
        JsonNode res = getJson("/api/citizen-accounts/{id}", id);
        assertThat(res.get("registry").isNull()).isTrue();
        assertThat(res.get("basicInfoMatched").asBoolean()).isFalse();
        res.get("items").forEach(i -> assertThat(i.get("result").asString()).isEqualTo("NOT_FOUND"));
    }

    @Test
    void detail_with_only_tam_tru_household_returns_null_household_fields() throws Exception {
        String tamTruCccd = "079199200011";
        insertFullMatchingRegistry(tamTruCccd, "Người Tạm Trú", "0912345678");
        jdbc.update("""
                INSERT INTO THANH_VIEN_HO (ID, ID_HO_GIA_DINH, SO_CCCD, QUAN_HE_VOI_CHU_HO, NGAY_VAO_HO,
                    DANG_CU_TRU, NGUOI_TAO, NGUOI_SUA)
                VALUES (gen_random_uuid(), ?, ?, 'CON', '2024-01-01', TRUE, ?, ?)""",
                UUID.fromString(TT_001), tamTruCccd, UUID.fromString(SYSTEM_USER), UUID.fromString(SYSTEM_USER));
        UUID id = citizenAccount(tamTruCccd, "Người Tạm Trú", "PENDING", Instant.now());

        JsonNode res = getJson("/api/citizen-accounts/{id}", id);
        JsonNode reg = res.get("registry");
        assertThat(reg.isNull()).isFalse();
        assertThat(reg.get("citizenId").asString()).isEqualTo(tamTruCccd);
        assertThat(reg.get("householdHeadCitizenId").isNull()).isTrue();
        assertThat(reg.get("householdHeadName").isNull()).isTrue();
        assertThat(reg.get("relationToHead").isNull()).isTrue();
    }

    @Test
    void citizen_token_forbidden_on_all_endpoints() throws Exception {
        String citizen = citizenToken();
        UUID id = citizenAccount("079199200012", "Người H", "PENDING", Instant.now());

        mvc.perform(get("/api/citizen-accounts").header("Authorization", citizen))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/citizen-accounts/{id}", id).header("Authorization", citizen))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/citizen-accounts/{id}/review", id).header("Authorization", citizen)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"decision\":\"APPROVE\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/citizen-accounts/auto-reject-mismatch").header("Authorization", citizen))
                .andExpect(status().isForbidden());
    }
}
