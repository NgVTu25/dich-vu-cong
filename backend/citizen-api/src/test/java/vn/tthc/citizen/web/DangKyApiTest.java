/* DD-API-CIT-001 – Đăng ký tài khoản Người dân (UT-001..UT-019, UT-023, UT-024, UT-091). */
package vn.tthc.citizen.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.ObjectMapper;
import vn.tthc.citizen.domain.NguoiDung;
import vn.tthc.citizen.domain.NguoiDungStatus;
import vn.tthc.citizen.domain.VaiTro;
import vn.tthc.citizen.repo.NguoiDungRepository;
import vn.tthc.citizen.test.PostgresTestcontainer;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestcontainer.class)
@ActiveProfiles("test")
@ExtendWith(OutputCaptureExtension.class)
class DangKyApiTest {

    private static final AtomicLong SEQ = new AtomicLong(System.nanoTime() % 1_000_000_000L);

    @Autowired MockMvc mvc;
    @Autowired NguoiDungRepository users;
    @Autowired JdbcTemplate jdbc;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired ObjectMapper json;

    static Map<String, Object> d0() {
        long n = SEQ.incrementAndGet();
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("fullName", "Nguyễn Văn Test");
        m.put("citizenId", String.format("%012d", 900_000_000_000L + n % 99_999_999_999L));
        m.put("phone", "0912345678");
        m.put("email", "user" + n + "@example.com");
        m.put("password", "Matkhau1");
        m.put("provinceCode", 1);
        m.put("provinceName", "Thành phố Hà Nội");
        m.put("wardCode", 4);
        m.put("wardName", "Phường Ba Đình");
        m.put("addressDetail", "Số 1 Hoàng Hoa Thám");
        return m;
    }

    static Map<String, Object> d0(String key, Object value) {
        Map<String, Object> m = d0();
        m.put(key, value);
        return m;
    }

    ResultActions register(Object body) throws Exception {
        String content = body instanceof String s ? s : json.writeValueAsString(body);
        return mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(content));
    }

    ResultActions expectFieldError(Map<String, Object> body, String field, String message) throws Exception {
        return register(body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MSG-E006"))
                .andExpect(jsonPath("$.message").value("Dữ liệu không hợp lệ."))
                .andExpect(jsonPath("$.fields." + field).value(message));
    }

    @Test
    void UT_001_validRequest_creates201AndStoresHashedPasswordAndAudit() throws Exception {
        Map<String, Object> body = d0();
        String cccd = (String) body.get("citizenId");
        register(body)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.username").value(cccd))
                .andExpect(jsonPath("$.citizenId").value(cccd))
                .andExpect(jsonPath("$.role").value("CITIZEN"))
                .andExpect(jsonPath("$.fullName").value("Nguyễn Văn Test"))
                .andExpect(jsonPath("$.email").value(body.get("email")))
                .andExpect(jsonPath("$.phone").value("0912345678"))
                .andExpect(jsonPath("$.agency").doesNotExist())
                .andExpect(jsonPath("$.provinceCode").value(1))
                .andExpect(jsonPath("$.provinceName").value("Thành phố Hà Nội"))
                .andExpect(jsonPath("$.wardCode").value(4))
                .andExpect(jsonPath("$.wardName").value("Phường Ba Đình"))
                .andExpect(jsonPath("$.addressDetail").value("Số 1 Hoàng Hoa Thám"));

        NguoiDung u = users.findByTenDangNhap(cccd).orElseThrow();
        assertThat(u.getMatKhauBam()).isNotEqualTo("Matkhau1");
        assertThat(passwordEncoder.matches("Matkhau1", u.getMatKhauBam())).isTrue();
        assertThat(u.getNguoiTao()).isEqualTo(u.getMaNguoiDung());
        assertThat(u.getNguoiSua()).isEqualTo(u.getMaNguoiDung());
    }

    @Test
    void UT_002_emailAndNames_areTrimmedAndEmailLowercased() throws Exception {
        Map<String, Object> body = d0();
        String email = (String) body.get("email");
        body.put("email", "  " + email.toUpperCase() + " ");
        body.put("fullName", "  Nguyễn Văn Test  ");
        register(body)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.fullName").value("Nguyễn Văn Test"));
    }

    @Test
    void UT_003_emptyBody_returnsAllRequiredFieldErrors() throws Exception {
        register("{}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MSG-E006"))
                .andExpect(jsonPath("$.fields.length()").value(8))
                .andExpect(jsonPath("$.fields.fullName").value("Vui lòng nhập Họ và tên."))
                .andExpect(jsonPath("$.fields.citizenId").value("Vui lòng nhập Số CCCD."))
                .andExpect(jsonPath("$.fields.phone").value("Vui lòng nhập Số điện thoại."))
                .andExpect(jsonPath("$.fields.email").value("Vui lòng nhập Email."))
                .andExpect(jsonPath("$.fields.password").value("Vui lòng nhập Mật khẩu."))
                .andExpect(jsonPath("$.fields.addressDetail").value("Vui lòng nhập Địa chỉ chi tiết."))
                .andExpect(jsonPath("$.fields.provinceCode").value("Vui lòng chọn Tỉnh/Thành phố."))
                .andExpect(jsonPath("$.fields.wardCode").value("Vui lòng chọn Phường/Xã."));
    }

    @Test
    void UT_004_blankFullName_returnsE001() throws Exception {
        expectFieldError(d0("fullName", "   "), "fullName", "Vui lòng nhập Họ và tên.");
    }

    @Test
    void UT_005_fullNameLength150Ok_151Rejected() throws Exception {
        register(d0("fullName", "A".repeat(150))).andExpect(status().isCreated());
        expectFieldError(d0("fullName", "A".repeat(151)), "fullName", "Họ và tên không được vượt quá 150 ký tự.");
    }

    @Test
    void UT_006_invalidCitizenId_returnsE002() throws Exception {
        for (String v : new String[] {"00109901234", "0010990123456", "00109901234a"}) {
            expectFieldError(d0("citizenId", v), "citizenId", "Số CCCD không đúng định dạng.");
        }
    }

    @Test
    void UT_007_invalidPhone_returnsE002() throws Exception {
        for (String v : new String[] {"1912345678", "091234567", "09123456789"}) {
            expectFieldError(d0("phone", v), "phone", "Số điện thoại không đúng định dạng.");
        }
    }

    @Test
    void UT_008_invalidEmail_returnsE002() throws Exception {
        for (String v : new String[] {"abc", "a@b", "a b@c.d"}) {
            expectFieldError(d0("email", v), "email", "Email không đúng định dạng.");
        }
    }

    @Test
    void UT_009_emailLength150Ok_151Rejected() throws Exception {
        String suffix = SEQ.incrementAndGet() + "@example.com";
        register(d0("email", "a".repeat(150 - suffix.length()) + suffix)).andExpect(status().isCreated());
        expectFieldError(d0("email", "a".repeat(151 - suffix.length()) + suffix), "email",
                "Email không được vượt quá 150 ký tự.");
    }

    @Test
    void UT_010_passwordLength7Rejected_8Ok() throws Exception {
        expectFieldError(d0("password", "Matkhu1"), "password",
                "Mật khẩu phải có ít nhất 8 ký tự, tối đa 72 ký tự (chữ có dấu tính 2–3 ký tự), gồm chữ hoa, chữ thường và chữ số.");
        register(d0("password", "Matkhau1")).andExpect(status().isCreated());
    }

    @Test
    void UT_011_passwordLength72Ok_73Rejected() throws Exception {
        register(d0("password", "Aa1" + "x".repeat(69))).andExpect(status().isCreated());
        expectFieldError(d0("password", "Aa1" + "x".repeat(70)), "password",
                "Mật khẩu phải có ít nhất 8 ký tự, tối đa 72 ký tự (chữ có dấu tính 2–3 ký tự), gồm chữ hoa, chữ thường và chữ số.");
    }

    @Test
    void UT_012_passwordMissingCharClass_returnsE003() throws Exception {
        for (String v : new String[] {"matkhau1", "MATKHAU1", "Matkhauu"}) {
            expectFieldError(d0("password", v), "password",
                    "Mật khẩu phải có ít nhất 8 ký tự, tối đa 72 ký tự (chữ có dấu tính 2–3 ký tự), gồm chữ hoa, chữ thường và chữ số.");
        }
    }

    @Test
    void UT_013_passwordOver72Bytes_returnsE003AndNotStored() throws Exception {
        Map<String, Object> body = d0("password", "Mậtkhẩu1".repeat(7));
        expectFieldError(body, "password", "Mật khẩu phải có ít nhất 8 ký tự, tối đa 72 ký tự (chữ có dấu tính 2–3 ký tự), gồm chữ hoa, chữ thường và chữ số.");
        assertThat(users.findByTenDangNhap((String) body.get("citizenId"))).isEmpty();
    }

    @Test
    void UT_014_nonPositiveCodes_returnE002() throws Exception {
        Map<String, Object> body = d0("provinceCode", 0);
        body.put("wardCode", -1);
        register(body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.provinceCode").value("Tỉnh/Thành phố không đúng định dạng."))
                .andExpect(jsonPath("$.fields.wardCode").value("Phường/Xã không đúng định dạng."));
    }

    @Test
    void UT_015_nameAndAddressLengthLimits() throws Exception {
        expectFieldError(d0("provinceName", "A".repeat(101)), "provinceCode",
                "Tỉnh/Thành phố không được vượt quá 100 ký tự.");
        register(d0("addressDetail", "A".repeat(255))).andExpect(status().isCreated());
        expectFieldError(d0("addressDetail", "A".repeat(256)), "addressDetail",
                "Địa chỉ chi tiết không được vượt quá 255 ký tự.");
    }

    @Test
    void UT_016_multipleInvalidFields_oneErrorPerField() throws Exception {
        Map<String, Object> body = d0("citizenId", "123");
        body.put("phone", "");
        body.put("email", "x");
        register(body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.length()").value(3))
                .andExpect(jsonPath("$.fields.citizenId").value("Số CCCD không đúng định dạng."))
                .andExpect(jsonPath("$.fields.phone").value("Vui lòng nhập Số điện thoại."))
                .andExpect(jsonPath("$.fields.email").value("Email không đúng định dạng."));
    }

    @Test
    void UT_017_duplicateCitizenId_returns409() throws Exception {
        long before = users.count();
        register(d0("citizenId", "001090000001"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MSG-E005"))
                .andExpect(jsonPath("$.message").value("Số CCCD hoặc Email đã được đăng ký trong hệ thống"));
        assertThat(users.count()).isEqualTo(before);
    }

    @Test
    void UT_018_duplicateEmailIgnoringCase_returns409() throws Exception {
        Map<String, Object> first = d0();
        register(first).andExpect(status().isCreated());
        register(d0("email", ((String) first.get("email")).toUpperCase()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MSG-E005"));
    }

    @Test
    void UT_019_unreadableJson_returnsE006WithoutFields() throws Exception {
        register("{not json")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MSG-E006"))
                .andExpect(jsonPath("$.fields").doesNotExist());
        register(d0("provinceCode", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MSG-E006"))
                .andExpect(jsonPath("$.fields").doesNotExist());
    }

    @Test
    void UT_023_traceIdHeader_isEchoedOrGenerated() throws Exception {
        mvc.perform(post("/api/auth/register").header("X-Trace-Id", "test-trace-0001")
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(d0())))
                .andExpect(header().string("X-Trace-Id", "test-trace-0001"));
        register(d0()).andExpect(header().string("X-Trace-Id",
                matchesPattern("^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$")));
    }

    @Test
    void UT_024_logs_maskCitizenIdAndOmitPersonalData(CapturedOutput output) throws Exception {
        Map<String, Object> body = d0();
        String cccd = (String) body.get("citizenId");
        register(body).andExpect(status().isCreated());
        register(body).andExpect(status().isConflict());
        assertThat(output.getOut()).contains("register.success userId=")
                .contains("register.conflict cccd=********" + cccd.substring(8))
                .doesNotContain(cccd)
                .doesNotContain((String) body.get("email"))
                .doesNotContain("Matkhau1");
    }

    // Hai yêu cầu trùng CCCD đến cùng lúc: cả hai qua bước kiểm tra, CSDL chặn yêu cầu sau và trả về cả giá trị trùng.
    @Test
    void uniqueViolationInDatabase_doesNotLogCitizenId(CapturedOutput output) {
        String cccd = (String) d0().get("citizenId");
        users.saveAndFlush(new NguoiDung(cccd, "x", "Nguyễn Văn Test", VaiTro.CITIZEN));
        assertThatThrownBy(() -> users.saveAndFlush(new NguoiDung(cccd, "x", "Nguyễn Văn Test", VaiTro.CITIZEN)))
                .isInstanceOfSatisfying(DataIntegrityViolationException.class, e ->
                        assertThat(((SQLException) e.getMostSpecificCause()).getSQLState()).isEqualTo("23505"));
        assertThat(output.getAll()).doesNotContain(cccd);
    }

    @Test
    void invalidDataInDatabase_returns500InsteadOfDuplicate(CapturedOutput output) throws Exception {
        Map<String, Object> body = d0("fullName", "Nguyễn\u0000Văn Test");
        register(body).andExpect(status().isInternalServerError()).andExpect(jsonPath("$.code").value("MSG-E999"));
        assertThat(output.getAll()).contains("Lỗi CSDL").doesNotContain((String) body.get("citizenId"));
    }

    @Test
    void UT_091_newAccount_isPendingWithoutReview() throws Exception {
        Map<String, Object> body = d0();
        register(body).andExpect(status().isCreated());
        NguoiDung u = users.findByTenDangNhap((String) body.get("citizenId")).orElseThrow();
        assertThat(u.getTrangThai()).isEqualTo(NguoiDungStatus.PENDING);
        assertThat(jdbc.queryForObject("SELECT ID_NGUOI_DUYET IS NULL AND NGAY_DUYET IS NULL AND GHI_CHU_DUYET IS NULL "
                + "FROM NGUOI_DUNG WHERE ID = ?", Boolean.class, u.getMaNguoiDung())).isTrue();
    }
}
