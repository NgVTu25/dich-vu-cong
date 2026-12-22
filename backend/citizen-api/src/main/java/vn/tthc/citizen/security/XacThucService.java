/* Đăng nhập tài khoản công dân và lấy thông tin người dùng hiện tại. */
package vn.tthc.citizen.security;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.MessageSource;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.tthc.citizen.domain.NguoiDung;
import vn.tthc.citizen.domain.NguoiDungStatus;
import vn.tthc.citizen.domain.VaiTro;
import vn.tthc.citizen.repo.NguoiDungRepository;
import vn.tthc.citizen.web.ApiException;

@Service
public class XacThucService {

    private static final Logger log = LoggerFactory.getLogger(XacThucService.class);
    private static final Locale VI = Locale.forLanguageTag("vi");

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
        if (!fields.isEmpty()) throw ApiException.invalidFields(fields);

        NguoiDung user = users.findByTenDangNhap(username.trim().toLowerCase(Locale.ROOT))
                .filter(u -> passwordEncoder.matches(password, u.getMatKhauBam()))
                .orElseThrow(() -> ApiException.unauthorized("Sai tên đăng nhập hoặc mật khẩu"));
        if (!allowedRoles.contains(user.getVaiTro())) {
            throw ApiException.forbidden("Tài khoản không có quyền truy cập phân hệ này");
        }
        if (user.getTrangThai() == NguoiDungStatus.PENDING) {
            log.info("login.blocked userId={} status=PENDING", user.getMaNguoiDung());
            throw ApiException.of(HttpStatus.FORBIDDEN, "MSG-E017");
        }
        if (user.getTrangThai() == NguoiDungStatus.REJECTED) {
            log.info("login.blocked userId={} status=REJECTED", user.getMaNguoiDung());
            throw ApiException.of(HttpStatus.FORBIDDEN, "MSG-E018", user.getGhiChuDuyet());
        }
        return new LoginResult(jwtService.issue(user), NguoiDungInfo.of(user));
    }

    @Transactional(readOnly = true)
    public NguoiDungInfo me() {
        return users.findById(CurrentUser.id()).map(NguoiDungInfo::of)
                .orElseThrow(() -> ApiException.unauthorized("Tài khoản không còn tồn tại"));
    }

    private void put(Map<String, String> f, String field, String code, Object... args) {
        f.put(field, messages.getMessage(code, args, VI));
    }

    public record LoginResult(JwtService.IssuedToken token, NguoiDungInfo user) {}
}
