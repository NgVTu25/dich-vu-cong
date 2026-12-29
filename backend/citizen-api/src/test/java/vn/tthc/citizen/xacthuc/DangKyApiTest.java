/* DD-API-CIT-001 – Đăng ký tài khoản Người dân (UT-001..UT-019, UT-023, UT-024, UT-091). */
package vn.tthc.citizen.xacthuc;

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
import vn.tthc.citizen.taikhoan.NguoiDung;
import vn.tthc.citizen.taikhoan.TrangThaiNguoiDung;
import vn.tthc.citizen.taikhoan.VaiTro;
import vn.tthc.citizen.taikhoan.NguoiDungRepository;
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
        m.put("hoTen", "Nguyễn Văn Test");
        m.put("soCccd", String.format("%012d", 900_000_000_000L + n % 99_999_999_999L));
        m.put("soDienThoai", "0912345678");
        m.put("email", "user" + n + "@example.com");
        m.put("matKhau", "Matkhau1");
        m.put("maTinh", 1);
        m.put("tenTinh", "Thành phố Hà Nội");
        m.put("maXa", 4);
        m.put("tenXa", "Phường Ba Đình");
        m.put("diaChiChiTiet", "Số 1 Hoàng Hoa Thám");
        return m;
    }

    static Map<String, Object> d0(String key, Object value) {
        Map<String, Object> m = d0();
        m.put(key, value);
        return m;
    }

    ResultActions register(Object body) throws Exception {
        String content = body instanceof String s ? s : json.writeValueAsString(body);
        return mvc.perform(post("/api/xac-thuc/dang-ky").contentType(MediaType.APPLICATION_JSON).content(content));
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
        String cccd = (String) body.get("soCccd");
        register(body)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.tenDangNhap").value(cccd))
                .andExpect(jsonPath("$.soCccd").value(cccd))
                .andExpect(jsonPath("$.vaiTro").value("CITIZEN"))
                .andExpect(jsonPath("$.hoTen").value("Nguyễn Văn Test"))
                .andExpect(jsonPath("$.email").value(body.get("email")))
                .andExpect(jsonPath("$.soDienThoai").value("0912345678"))
                .andExpect(jsonPath("$.donVi").doesNotExist())
                .andExpect(jsonPath("$.maTinh").value(1))
                .andExpect(jsonPath("$.tenTinh").value("Thành phố Hà Nội"))
                .andExpect(jsonPath("$.maXa").value(4))
                .andExpect(jsonPath("$.tenXa").value("Phường Ba Đình"))
                .andExpect(jsonPath("$.diaChiChiTiet").value("Số 1 Hoàng Hoa Thám"));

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
        body.put("hoTen", "  Nguyễn Văn Test  ");
        register(body)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.hoTen").value("Nguyễn Văn Test"));
    }

    @Test
    void UT_003_emptyBody_returnsAllRequiredFieldErrors() throws Exception {
        register("{}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MSG-E006"))
                .andExpect(jsonPath("$.fields.length()").value(8))
                .andExpect(jsonPath("$.fields.hoTen").value("Vui lòng nhập Họ và tên."))
                .andExpect(jsonPath("$.fields.soCccd").value("Vui lòng nhập Số CCCD."))
                .andExpect(jsonPath("$.fields.soDienThoai").value("Vui lòng nhập Số điện thoại."))
                .andExpect(jsonPath("$.fields.email").value("Vui lòng nhập Email."))
                .andExpect(jsonPath("$.fields.matKhau").value("Vui lòng nhập Mật khẩu."))
                .andExpect(jsonPath("$.fields.diaChiChiTiet").value("Vui lòng nhập Địa chỉ chi tiết."))
                .andExpect(jsonPath("$.fields.maTinh").value("Vui lòng chọn Tỉnh/Thành phố."))
                .andExpect(jsonPath("$.fields.maXa").value("Vui lòng chọn Phường/Xã."));
    }

    @Test
    void UT_004_blankFullName_returnsE001() throws Exception {
        expectFieldError(d0("hoTen", "   "), "hoTen", "Vui lòng nhập Họ và tên.");
    }

    @Test
    void UT_005_fullNameLength150Ok_151Rejected() throws Exception {
        register(d0("hoTen", "A".repeat(150))).andExpect(status().isCreated());
        expectFieldError(d0("hoTen", "A".repeat(151)), "hoTen", "Họ và tên không được vượt quá 150 ký tự.");
    }

    @Test
    void UT_006_invalidCitizenId_returnsE002() throws Exception {
        for (String v : new String[] {"00109901234", "0010990123456", "00109901234a"}) {
            expectFieldError(d0("soCccd", v), "soCccd", "Số CCCD không đúng định dạng.");
        }
    }

    @Test
    void UT_007_invalidPhone_returnsE002() throws Exception {
        for (String v : new String[] {"1912345678", "091234567", "09123456789"}) {
            expectFieldError(d0("soDienThoai", v), "soDienThoai", "Số điện thoại không đúng định dạng.");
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
        expectFieldError(d0("matKhau", "Matkhu1"), "matKhau",
                "Mật khẩu phải từ 8 đến 72 ký tự, gồm chữ hoa, chữ thường và chữ số, không dùng chữ có dấu.");
        register(d0("matKhau", "Matkhau1")).andExpect(status().isCreated());
    }

    @Test
    void UT_011_passwordLength72Ok_73Rejected() throws Exception {
        register(d0("matKhau", "Aa1" + "x".repeat(69))).andExpect(status().isCreated());
        expectFieldError(d0("matKhau", "Aa1" + "x".repeat(70)), "matKhau",
                "Mật khẩu phải từ 8 đến 72 ký tự, gồm chữ hoa, chữ thường và chữ số, không dùng chữ có dấu.");
    }

    @Test
    void UT_012_passwordMissingCharClass_returnsE003() throws Exception {
        for (String v : new String[] {"matkhau1", "MATKHAU1", "Matkhauu"}) {
            expectFieldError(d0("matKhau", v), "matKhau",
                    "Mật khẩu phải từ 8 đến 72 ký tự, gồm chữ hoa, chữ thường và chữ số, không dùng chữ có dấu.");
        }
    }

    @Test
    void UT_013_passwordWithAccents_returnsE003AndNotStored() throws Exception {
        Map<String, Object> body = d0("matKhau", "Mậtkhẩu1");
        expectFieldError(body, "matKhau", "Mật khẩu phải từ 8 đến 72 ký tự, gồm chữ hoa, chữ thường và chữ số, không dùng chữ có dấu.");
        assertThat(users.findByTenDangNhap((String) body.get("soCccd"))).isEmpty();
    }

    @Test
    void UT_014_nonPositiveCodes_returnE002() throws Exception {
        Map<String, Object> body = d0("maTinh", 0);
        body.put("maXa", -1);
        register(body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.maTinh").value("Tỉnh/Thành phố không đúng định dạng."))
                .andExpect(jsonPath("$.fields.maXa").value("Phường/Xã không đúng định dạng."));
    }

    @Test
    void UT_015_nameAndAddressLengthLimits() throws Exception {
        expectFieldError(d0("tenTinh", "A".repeat(101)), "maTinh",
                "Tỉnh/Thành phố không được vượt quá 100 ký tự.");
        register(d0("diaChiChiTiet", "A".repeat(255))).andExpect(status().isCreated());
        expectFieldError(d0("diaChiChiTiet", "A".repeat(256)), "diaChiChiTiet",
                "Địa chỉ chi tiết không được vượt quá 255 ký tự.");
    }

    @Test
    void UT_016_multipleInvalidFields_oneErrorPerField() throws Exception {
        Map<String, Object> body = d0("soCccd", "123");
        body.put("soDienThoai", "");
        body.put("email", "x");
        register(body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.length()").value(3))
                .andExpect(jsonPath("$.fields.soCccd").value("Số CCCD không đúng định dạng."))
                .andExpect(jsonPath("$.fields.soDienThoai").value("Vui lòng nhập Số điện thoại."))
                .andExpect(jsonPath("$.fields.email").value("Email không đúng định dạng."));
    }

    @Test
    void UT_017_duplicateCitizenId_returns409() throws Exception {
        long before = users.count();
        register(d0("soCccd", "001090000001"))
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
        register(d0("maTinh", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MSG-E006"))
                .andExpect(jsonPath("$.fields").doesNotExist());
    }

    @Test
    void UT_023_traceIdHeader_isEchoedOrGenerated() throws Exception {
        mvc.perform(post("/api/xac-thuc/dang-ky").header("X-Trace-Id", "test-trace-0001")
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(d0())))
                .andExpect(header().string("X-Trace-Id", "test-trace-0001"));
        register(d0()).andExpect(header().string("X-Trace-Id",
                matchesPattern("^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$")));
    }

    @Test
    void UT_024_logs_maskCitizenIdAndOmitPersonalData(CapturedOutput output) throws Exception {
        Map<String, Object> body = d0();
        String cccd = (String) body.get("soCccd");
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
        String cccd = (String) d0().get("soCccd");
        users.saveAndFlush(new NguoiDung(cccd, "x", "Nguyễn Văn Test", VaiTro.CITIZEN));
        assertThatThrownBy(() -> users.saveAndFlush(new NguoiDung(cccd, "x", "Nguyễn Văn Test", VaiTro.CITIZEN)))
                .isInstanceOfSatisfying(DataIntegrityViolationException.class, e ->
                        assertThat(((SQLException) e.getMostSpecificCause()).getSQLState()).isEqualTo("23505"));
        assertThat(output.getAll()).doesNotContain(cccd);
    }

    @Test
    void nulCharacter_returns400InsteadOfDuplicate(CapturedOutput output) throws Exception {
        Map<String, Object> body = d0("hoTen", "Nguyễn\u0000Văn Test");
        register(body).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("MSG-E006"));
        assertThat(output.getAll()).doesNotContain((String) body.get("soCccd"));
    }

    @Test
    void UT_091_newAccount_isPendingWithoutReview() throws Exception {
        Map<String, Object> body = d0();
        register(body).andExpect(status().isCreated());
        NguoiDung u = users.findByTenDangNhap((String) body.get("soCccd")).orElseThrow();
        assertThat(u.getTrangThai()).isEqualTo(TrangThaiNguoiDung.PENDING);
        assertThat(jdbc.queryForObject("SELECT ID_NGUOI_DUYET IS NULL AND NGAY_DUYET IS NULL AND GHI_CHU_DUYET IS NULL "
                + "FROM NGUOI_DUNG WHERE ID = ?", Boolean.class, u.getMaNguoiDung())).isTrue();
    }

    private NguoiDung registerThenReject(Map<String, Object> body) throws Exception {
        register(body).andExpect(status().isCreated());
        jdbc.update("UPDATE NGUOI_DUNG SET TRANG_THAI = 'REJECTED', GHI_CHU_DUYET = 'Sai số điện thoại', NGAY_DUYET = now(), "
                + "NGAY_TAO = now() - INTERVAL '3 days' WHERE SO_CCCD = ?", body.get("soCccd"));
        return users.findByTenDangNhap((String) body.get("soCccd")).orElseThrow();
    }

    @Test
    void rejectedAccount_canRegisterAgain_andWaitsForNewReview() throws Exception {
        Map<String, Object> body = d0();
        NguoiDung rejected = registerThenReject(body);
        body.put("hoTen", "Trần Thị Chủ Thật");
        body.put("matKhau", "Matkhau2");
        body.put("email", "that-" + body.get("email"));
        register(body).andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(rejected.getMaNguoiDung().toString()))
                .andExpect(jsonPath("$.hoTen").value("Trần Thị Chủ Thật"));

        NguoiDung u = users.findById(rejected.getMaNguoiDung()).orElseThrow();
        assertThat(u.getTrangThai()).isEqualTo(TrangThaiNguoiDung.PENDING);
        assertThat(u.getGhiChuDuyet()).isNull();
        assertThat(u.getNgayDuyet()).isNull();
        assertThat(u.getEmail()).isEqualTo(body.get("email"));
        assertThat(u.getNgayTao()).isAfter(rejected.getNgayTao());
        assertThat(passwordEncoder.matches("Matkhau2", u.getMatKhauBam())).isTrue();
        register(body).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("MSG-E005"));
    }

    @Test
    void rejectedAccount_doesNotKeepEmailOfSomeoneElse() throws Exception {
        Map<String, Object> body = d0();
        NguoiDung rejected = registerThenReject(body);
        register(d0("email", body.get("email"))).andExpect(status().isCreated());
        NguoiDung u = users.findById(rejected.getMaNguoiDung()).orElseThrow();
        assertThat(u.getEmail()).isNull();
        assertThat(u.getTrangThai()).isEqualTo(TrangThaiNguoiDung.REJECTED);
    }

    @Test
    void rejectedAccount_registerAgainWithEmailInUse_returns409AndChangesNothing() throws Exception {
        Map<String, Object> other = d0();
        register(other).andExpect(status().isCreated());
        Map<String, Object> body = d0();
        NguoiDung rejected = registerThenReject(body);
        String oldEmail = (String) body.put("email", other.get("email"));
        register(body).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("MSG-E005"));
        NguoiDung u = users.findById(rejected.getMaNguoiDung()).orElseThrow();
        assertThat(u.getTrangThai()).isEqualTo(TrangThaiNguoiDung.REJECTED);
        assertThat(u.getEmail()).isEqualTo(oldEmail);
    }
}
