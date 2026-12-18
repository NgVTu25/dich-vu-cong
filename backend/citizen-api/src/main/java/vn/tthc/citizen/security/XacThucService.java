/*
 * Đăng nhập, đăng ký, cập nhật tài khoản người dân và phát hành JWT (DD-API-CIT-001, 011..013). Chỉ báo trạng thái
 * tài khoản sau khi mật khẩu đúng; mật khẩu tối đa 72 byte do giới hạn của BCrypt.
 */
package vn.tthc.citizen.security;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.MessageSource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.tthc.citizen.domain.NguoiDung;
import vn.tthc.citizen.domain.NguoiDungStatus;
import vn.tthc.citizen.domain.VaiTro;
import vn.tthc.citizen.repo.NguoiDungRepository;
import vn.tthc.citizen.web.ApiException;
import vn.tthc.citizen.web.XacThucController.ChangePasswordRequest;
import vn.tthc.citizen.web.XacThucController.RegisterRequest;
import vn.tthc.citizen.web.XacThucController.UpdateProfileRequest;

@Service
public class XacThucService {

    private static final Logger log = LoggerFactory.getLogger(XacThucService.class);
    private static final Locale VI = Locale.forLanguageTag("vi");
    private static final Pattern CITIZEN_ID = Pattern.compile("^[0-9]{12}$");
    private static final Pattern PHONE = Pattern.compile("^0[0-9]{9}$");
    private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private static final Pattern PASSWORD = Pattern.compile("^(?=.*[a-z])(?=.*[A-Z])(?=.*[0-9]).{8,72}$");

    private final NguoiDungRepository users;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final MessageSource messages;

    public XacThucService(NguoiDungRepository users, PasswordEncoder passwordEncoder, JwtService jwtService,
                          MessageSource messages) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.messages = messages;
    }

    @Transactional(readOnly = true)
    public LoginResult login(String username, String password, Set<VaiTro> allowedRoles) {
        Map<String, String> fields = new LinkedHashMap<>();
        if (username == null || username.isBlank()) put(fields, "username", "MSG-E001", "Tên đăng nhập");
        if (password == null || password.isBlank()) put(fields, "password", "MSG-E001", "Mật khẩu");
        if (!fields.isEmpty()) {
            throw ApiException.invalidFields(fields);
        }
        NguoiDung user = users.findByUsername(username.trim().toLowerCase())
                .filter(u -> passwordEncoder.matches(password, u.getPasswordHash()))
                .orElseThrow(() -> ApiException.unauthorized("Sai tên đăng nhập hoặc mật khẩu"));
        if (!allowedRoles.contains(user.getRole())) {
            throw ApiException.forbidden("Tài khoản không có quyền truy cập phân hệ này");
        }
        if (user.getStatus() == NguoiDungStatus.PENDING) {
            log.info("login.blocked userId={} status=PENDING", user.getId());
            throw ApiException.of(HttpStatus.FORBIDDEN, "MSG-E017");
        }
        if (user.getStatus() == NguoiDungStatus.REJECTED) {
            log.info("login.blocked userId={} status=REJECTED", user.getId());
            throw ApiException.of(HttpStatus.FORBIDDEN, "MSG-E018", user.getReviewNote());
        }
        return new LoginResult(jwtService.issue(user), NguoiDungInfo.of(user));
    }

    @Transactional(timeout = 3)
    public NguoiDungInfo registerCitizen(RegisterRequest req) {
        Map<String, String> fields = validate(req);
        if (!fields.isEmpty()) {
            throw ApiException.invalidFields(fields);
        }
        if (users.existsByCitizenIdOrUsernameOrEmailIgnoreCase(req.citizenId(), req.citizenId(), req.email())) {
            throw conflict(req.citizenId());
        }
        NguoiDung user = new NguoiDung(req.citizenId(), passwordEncoder.encode(req.password()), req.fullName(), VaiTro.CITIZEN);
        user.setCitizenId(req.citizenId());
        user.setStatus(NguoiDungStatus.PENDING);
        user.setEmail(req.email());
        user.setPhone(req.phone());
        user.setAddress(req.provinceCode(), req.provinceName(), req.wardCode(), req.wardName(), req.addressDetail());
        user.setAuditUser(user.getId());
        try {
            users.saveAndFlush(user);
        } catch (DataIntegrityViolationException e) {
            throw conflict(req.citizenId());
        }
        log.info("register.success userId={}", user.getId());
        return NguoiDungInfo.of(user);
    }

    private ApiException conflict(String citizenId) {
        log.info("register.conflict cccd={}", maskCitizenId(citizenId));
        return ApiException.of(HttpStatus.CONFLICT, "MSG-E005");
    }

    static String maskCitizenId(String cccd) {
        return "********" + cccd.substring(cccd.length() - 4);
    }

    private Map<String, String> validate(RegisterRequest r) {
        Map<String, String> f = new LinkedHashMap<>();
        if (isBlank(r.fullName())) put(f, "fullName", "MSG-E001", "Họ và tên");
        else if (r.fullName().length() > 150) put(f, "fullName", "MSG-E007", "Họ và tên", 150);
        if (isBlank(r.citizenId())) put(f, "citizenId", "MSG-E001", "Số CCCD");
        else if (!CITIZEN_ID.matcher(r.citizenId()).matches()) put(f, "citizenId", "MSG-E002", "Số CCCD");
        if (isBlank(r.phone())) put(f, "phone", "MSG-E001", "Số điện thoại");
        else if (!PHONE.matcher(r.phone()).matches()) put(f, "phone", "MSG-E002", "Số điện thoại");
        if (isBlank(r.email())) put(f, "email", "MSG-E001", "Email");
        else if (r.email().length() > 150) put(f, "email", "MSG-E007", "Email", 150);
        else if (!EMAIL.matcher(r.email()).matches()) put(f, "email", "MSG-E002", "Email");
        if (r.password() == null || r.password().isEmpty()) put(f, "password", "MSG-E001", "Mật khẩu");
        else if (!PASSWORD.matcher(r.password()).matches()) put(f, "password", "MSG-E003");
        checkPlace(f, "provinceCode", r.provinceCode(), r.provinceName(), "Tỉnh/Thành phố");
        checkPlace(f, "wardCode", r.wardCode(), r.wardName(), "Phường/Xã");
        if (isBlank(r.addressDetail())) put(f, "addressDetail", "MSG-E001", "Địa chỉ chi tiết");
        else if (r.addressDetail().length() > 255) put(f, "addressDetail", "MSG-E007", "Địa chỉ chi tiết", 255);
        if (f.isEmpty() && r.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            put(f, "password", "MSG-E003");
        }
        return f;
    }

    private void checkPlace(Map<String, String> f, String key, Integer code, String name, String label) {
        if (code == null || isBlank(name)) put(f, key, "MSG-E008", label);
        else if (code <= 0) put(f, key, "MSG-E002", label);
        else if (name.length() > 100) put(f, key, "MSG-E007", label, 100);
    }

    private void put(Map<String, String> f, String field, String code, Object... args) {
        f.put(field, messages.getMessage(code, args, VI));
    }

    private static boolean isBlank(String s) {
        return s == null || s.isEmpty();
    }

    @Transactional(readOnly = true)
    public NguoiDungInfo me() {
        return users.findById(CurrentUser.id()).map(NguoiDungInfo::of)
                .orElseThrow(() -> ApiException.unauthorized("Tài khoản không còn tồn tại"));
    }

    @Transactional(timeout = 3)
    public NguoiDungInfo updateProfile(UpdateProfileRequest req) {
        String email = req == null ? null : req.email();
        String phone = req == null ? null : req.phone();
        Map<String, String> fields = new LinkedHashMap<>();
        if (isBlank(phone)) put(fields, "phone", "MSG-E001", "Số điện thoại");
        else if (!PHONE.matcher(phone).matches()) put(fields, "phone", "MSG-E002", "Số điện thoại");

        if (isBlank(email)) put(fields, "email", "MSG-E001", "Email");
        else if (email.length() > 150) put(fields, "email", "MSG-E007", "Email", 150);
        else if (!EMAIL.matcher(email).matches()) put(fields, "email", "MSG-E002", "Email");

        if (!fields.isEmpty()) {
            throw ApiException.invalidFields(fields);
        }
        NguoiDung user = users.findById(CurrentUser.id())
                .orElseThrow(() -> ApiException.unauthorized("Tài khoản không còn tồn tại"));
        if (users.existsByEmailIgnoreCaseAndIdNot(email, user.getId())) {
            throw ApiException.of(HttpStatus.CONFLICT, "MSG-E022");
        }
        user.setEmail(email);
        user.setPhone(phone);
        user.markUpdated(user.getId(), Instant.now());
        try {
            users.saveAndFlush(user);
        } catch (DataIntegrityViolationException e) {
            throw ApiException.of(HttpStatus.CONFLICT, "MSG-E022");
        }
        log.info("profile.updated userId={}", user.getId());
        return NguoiDungInfo.of(user);
    }

    @Transactional(timeout = 3)
    public void changePassword(ChangePasswordRequest req) {
        String currentPassword = req == null ? null : req.currentPassword();
        String newPassword = req == null ? null : req.newPassword();
        Map<String, String> fields = new LinkedHashMap<>();
        if (currentPassword == null || currentPassword.isEmpty()) {
            put(fields, "currentPassword", "MSG-E001", "Mật khẩu hiện tại");
        }
        if (newPassword == null || newPassword.isEmpty()) {
            put(fields, "newPassword", "MSG-E001", "Mật khẩu mới");
        } else if (!PASSWORD.matcher(newPassword).matches()
                || newPassword.getBytes(StandardCharsets.UTF_8).length > 72) {
            put(fields, "newPassword", "MSG-E003");
        }
        if (!fields.isEmpty()) {
            throw ApiException.invalidFields(fields);
        }
        NguoiDung user = users.findById(CurrentUser.id())
                .orElseThrow(() -> ApiException.unauthorized("Tài khoản không còn tồn tại"));
        if (!passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
            put(fields, "currentPassword", "MSG-E023");
            throw ApiException.invalidFields(fields);
        }
        if (passwordEncoder.matches(newPassword, user.getPasswordHash())) {
            put(fields, "newPassword", "MSG-E024");
            throw ApiException.invalidFields(fields);
        }
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        user.markUpdated(user.getId(), Instant.now());
        users.saveAndFlush(user);
        log.info("password.changed userId={}", user.getId());
    }

    public record LoginResult(JwtService.IssuedToken token, NguoiDungInfo user) {}
}
