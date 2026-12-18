/*
 * Đăng nhập, cập nhật tài khoản cán bộ và phát hành JWT (API-OFF-012, 013). Chỉ vai trò được phép của phân hệ mới
 * đăng nhập được.
 */
package vn.tthc.officer.security;

import java.nio.charset.StandardCharsets;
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
import vn.tthc.officer.domain.NguoiDung;
import vn.tthc.officer.domain.VaiTro;
import vn.tthc.officer.repo.NguoiDungRepository;
import vn.tthc.officer.web.ApiException;
import vn.tthc.officer.web.XacThucController.ChangePasswordRequest;
import vn.tthc.officer.web.XacThucController.UpdateProfileRequest;

@Service
public class XacThucService {

    private static final Logger log = LoggerFactory.getLogger(XacThucService.class);
    private static final Locale VI = Locale.forLanguageTag("vi");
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
                .filter(u -> passwordEncoder.matches(password, u.passwordHash()))
                .orElseThrow(() -> ApiException.unauthorized("Sai tên đăng nhập hoặc mật khẩu"));
        if (!allowedRoles.contains(user.role())) {
            throw ApiException.forbidden("Tài khoản không có quyền truy cập phân hệ này");
        }
        return new LoginResult(jwtService.issue(user), NguoiDungInfo.of(user));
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
        if (users.emailUsedByOther(email, user.id())) {
            throw ApiException.of(HttpStatus.CONFLICT, "MSG-E022");
        }
        try {
            users.updateContact(user.id(), email, phone);
        } catch (DataIntegrityViolationException e) {
            throw ApiException.of(HttpStatus.CONFLICT, "MSG-E022");
        }
        log.info("profile.updated userId={}", user.id());
        return me();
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
        if (!passwordEncoder.matches(currentPassword, user.passwordHash())) {
            put(fields, "currentPassword", "MSG-E023");
            throw ApiException.invalidFields(fields);
        }
        if (passwordEncoder.matches(newPassword, user.passwordHash())) {
            put(fields, "newPassword", "MSG-E024");
            throw ApiException.invalidFields(fields);
        }
        users.updatePassword(user.id(), passwordEncoder.encode(newPassword));
        log.info("password.changed userId={}", user.id());
    }

    private void put(Map<String, String> f, String field, String code, Object... args) {
        f.put(field, messages.getMessage(code, args, VI));
    }

    private static boolean isBlank(String s) {
        return s == null || s.isEmpty();
    }

    public record LoginResult(JwtService.IssuedToken token, NguoiDungInfo user) {}
}
