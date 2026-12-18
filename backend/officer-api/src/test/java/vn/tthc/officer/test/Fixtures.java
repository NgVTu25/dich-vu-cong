/* Dữ liệu test phía cán bộ: officer-api không có API tạo hồ sơ nên chèn thẳng bằng JdbcTemplate. */
package vn.tthc.officer.test;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;
import vn.tthc.officer.repo.NguoiDungRepository;
import vn.tthc.officer.security.JwtService;

public final class Fixtures {

    public static final UUID CONGDAN1 = UUID.fromString("4ac99b77-6a33-4bbe-9f26-c39af18aab6e");
    public static final UUID CONGDAN2 = UUID.fromString("b3784f18-e38a-4d7a-8720-b36fe756a45e");

    private Fixtures() {
    }

    public static void clean(JdbcTemplate jdbc) {
        jdbc.update("DELETE FROM LICH_SU_HO_SO");
        jdbc.update("DELETE FROM TEP_HO_SO");
        jdbc.update("DELETE FROM HO_SO");
        jdbc.update("DELETE FROM NGUOI_DUNG WHERE VAI_TRO = 'CITIZEN' "
                + "AND TEN_DANG_NHAP NOT IN ('001090000001', '001090000002', '001192000002', '001065000005', '001080000009')");
    }

    public static String officerToken(MockMvc mvc, ObjectMapper json) throws Exception {
        String body = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"canbo1\",\"password\":\"Canbo@123\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return "Bearer " + json.readTree(body).get("accessToken").asString();
    }

    public static String citizenToken(JwtService jwt, NguoiDungRepository users) {
        return "Bearer " + jwt.issue(users.findByUsername("001090000001").orElseThrow()).value();
    }

    public static UUID application(JdbcTemplate jdbc, String procedureCode, UUID applicant, String status,
                                   String formData, LocalDate dueDate, Instant submittedAt) {
        UUID id = UUID.randomUUID();
        String code = "DRAFT".equals(status) ? null : "HS-20261217-" + String.format("%06d", Math.abs(id.hashCode() % 1_000_000));
        jdbc.update("""
                INSERT INTO HO_SO (ID, MA_HO_SO, ID_THU_TUC, ID_NGUOI_NOP, TRANG_THAI, DU_LIEU_TO_KHAI, NGAY_NOP, HAN_GIAI_QUYET,
                                   NGAY_TAO, NGAY_SUA, PHIEN_BAN_BIEU_MAU, NGUOI_TAO, NGUOI_SUA)
                SELECT ?, ?, p.ID, ?, ?, ?::jsonb, ?, ?, now(), now(), p.PHIEN_BAN, ?, ?
                  FROM THU_TUC p WHERE p.MA_THU_TUC = ?""",
                id, code, applicant, status, formData,
                submittedAt == null ? null : Timestamp.from(submittedAt), dueDate, applicant, applicant, procedureCode);
        return id;
    }

    public static UUID submitted(JdbcTemplate jdbc, String procedureCode, UUID applicant, String formData) {
        return application(jdbc, procedureCode, applicant, "SUBMITTED", formData, LocalDate.of(2026, 12, 24),
                Instant.parse("2026-12-17T02:00:00Z"));
    }

    public static UUID document(JdbcTemplate jdbc, UUID applicationId, String docCode, String fileName, UUID by) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO TEP_HO_SO (ID, ID_HO_SO, MA_GIAY_TO, TEN_TEP, LOAI_TEP, DUNG_LUONG,
                                       KHOA_LUU_TRU, ID_NGUOI_TAI, NGAY_TAI, NGUOI_TAO, NGUOI_SUA)
                VALUES (?, ?, ?, ?, 'application/pdf', 5, ?, ?, now(), ?, ?)""",
                id, applicationId, docCode, fileName, "applications/" + applicationId + "/" + id, by, by, by);
        return id;
    }

    public static void event(JdbcTemplate jdbc, UUID applicationId, String action, String from, String to, UUID actor,
                             Instant at) {
        jdbc.update("""
                INSERT INTO LICH_SU_HO_SO (ID, ID_HO_SO, ID_NGUOI_THUC_HIEN, THAO_TAC, TRANG_THAI_TRUOC, TRANG_THAI_SAU,
                                            NGAY_TAO, NGUOI_TAO, NGUOI_SUA)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)""",
                UUID.randomUUID(), applicationId, actor, action, from, to, Timestamp.from(at), actor, actor);
    }

    public static UUID citizenAccount(JdbcTemplate jdbc, String citizenId, String fullName, String status,
                                      Instant createdAt) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO NGUOI_DUNG (ID, TEN_DANG_NHAP, MAT_KHAU_BAM, HO_TEN, VAI_TRO, SO_CCCD, EMAIL, SO_DIEN_THOAI,
                                        MA_TINH, TEN_TINH, MA_XA, TEN_XA, DIA_CHI_CHI_TIET,
                                        NGAY_TAO, NGUOI_TAO, NGAY_SUA, NGUOI_SUA, TRANG_THAI)
                VALUES (?, ?, '$2a$10$Z0PsTisNQNcm5q8aqauMve8i3W1xeYiwGzYLzuCBHbOwgMBVOvGbu', ?, 'CITIZEN', ?, ?,
                        '0912345678', 1, 'Thành phố Hà Nội', 8, 'Phường Ngọc Hà', 'Số 7 phố Đội Cấn', ?, ?, ?, ?, ?)""",
                id, citizenId, fullName, citizenId, citizenId + "@example.com",
                Timestamp.from(createdAt), id, Timestamp.from(createdAt), id, status);
        return id;
    }
}
