/** Đăng nhập và lấy thông tin cán bộ/quản trị viên hiện tại. */
package vn.tthc.officer.security;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.MessageSource;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.tthc.officer.domain.NguoiDung;
import vn.tthc.officer.domain.NguoiDungStatus;
import vn.tthc.officer.domain.VaiTro;
import vn.tthc.officer.repo.NguoiDungRepository;
import vn.tthc.officer.web.ApiException;

@Service
public class XacThucService {

    private static final Logger log = LoggerFactory.getLogger(XacThucService.class);
    private static final Locale VI = Locale.forLanguageTag("vi");

    private final NguoiDungRepository nguoiDungRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final MessageSource messages;

    public XacThucService(NguoiDungRepository nguoiDungRepository, PasswordEncoder passwordEncoder,
                          JwtService jwtService, MessageSource messages) {
        this.nguoiDungRepository = nguoiDungRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.messages = messages;
    }

    @Transactional(readOnly = true)
    public LoginResult login(String username, String password, Set<VaiTro> allowedRoles) {
        Map<String, String> fields = new LinkedHashMap<>();
        if (username == null || username.isBlank()) {
            fields.put("username", messages.getMessage("MSG-E001", new Object[] {"Tên đăng nhập"}, VI));
        }
        if (password == null || password.isBlank()) {
            fields.put("password", messages.getMessage("MSG-E001", new Object[] {"Mật khẩu"}, VI));
        }
        if (!fields.isEmpty()) throw ApiException.duLieuKhongHopLe(fields);

        NguoiDung user = nguoiDungRepository.findByTenDangNhap(username.trim().toLowerCase(Locale.ROOT))
                .filter(u -> passwordEncoder.matches(password, u.getMatKhauBam()))
                .orElseThrow(() -> ApiException.chuaXacThuc("Sai tên đăng nhập hoặc mật khẩu"));
        if (!allowedRoles.contains(user.getVaiTro())) {
            throw ApiException.khongCoQuyen("Tài khoản không có quyền truy cập phân hệ này");
        }
        if (user.getTrangThai() != NguoiDungStatus.ACTIVE) {
            log.info("login.blocked userId={} status={}", user.getMaNguoiDung(), user.getTrangThai());
            throw ApiException.khongCoQuyen("Tài khoản không hoạt động");
        }
        return new LoginResult(jwtService.issue(user), NguoiDungInfo.tuNguoiDung(user));
    }

    @Transactional(readOnly = true)
    public NguoiDungInfo me() {
        return nguoiDungRepository.findById(CurrentUser.layMaNguoiDung()).map(NguoiDungInfo::tuNguoiDung)
                .orElseThrow(() -> ApiException.chuaXacThuc("Tài khoản không còn tồn tại"));
    }

    public record LoginResult(JwtService.IssuedToken token, NguoiDungInfo user) {}
}
