/* Đăng nhập, đăng ký tài khoản công dân và lấy thông tin người dùng hiện tại. */
package vn.tthc.citizen.security;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;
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
import vn.tthc.citizen.web.XacThucController.RegisterRequest;

@Service
public class XacThucService {

    private static final Logger log = LoggerFactory.getLogger(XacThucService.class);
    private static final Locale VI = Locale.forLanguageTag("vi");
    private static final Pattern DINH_DANG_CCCD = Pattern.compile("^[0-9]{12}$");
    private static final Pattern DINH_DANG_SO_DIEN_THOAI = Pattern.compile("^0[0-9]{9}$");
    private static final Pattern DINH_DANG_EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private static final Pattern DINH_DANG_MAT_KHAU = Pattern.compile("^(?=.*[a-z])(?=.*[A-Z])(?=.*[0-9]).{8,}$");
    private static final int HO_TEN_TOI_DA = 150;
    private static final int EMAIL_TOI_DA = 150;
    private static final int TEN_TINH_XA_TOI_DA = 100;
    private static final int DIA_CHI_TOI_DA = 255;
    private static final int MAT_KHAU_TOI_DA_BYTE = 72; // giới hạn của BCrypt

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
        if (username == null || username.isBlank()) put(fields, "username", "MSG-E001");
        if (password == null || password.isBlank()) put(fields, "password", "MSG-E001");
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

    @Transactional(timeout = 3)
    public NguoiDungInfo registerCitizen(RegisterRequest req) {
        Map<String, String> fields = validate(req);
        if (!fields.isEmpty()) throw ApiException.invalidFields(fields);
        if (users.existsBySoCanCuocCongDanOrTenDangNhapOrEmailIgnoreCase(req.citizenId(), req.citizenId(), req.email())) {
            throw conflict(req.citizenId());
        }
        NguoiDung user = new NguoiDung(req.citizenId(), passwordEncoder.encode(req.password()), req.fullName(), VaiTro.CITIZEN);
        user.setSoCanCuocCongDan(req.citizenId());
        user.setTrangThai(NguoiDungStatus.PENDING);
        user.setEmail(req.email());
        user.setSoDienThoai(req.phone());
        user.setDiaChi(req.provinceCode(), req.provinceName(), req.wardCode(), req.wardName(), req.addressDetail());
        try {
            users.saveAndFlush(user);
        } catch (DataIntegrityViolationException e) {
            throw conflict(req.citizenId());
        }
        log.info("register.success userId={}", user.getMaNguoiDung());
        return NguoiDungInfo.of(user);
    }

    private ApiException conflict(String citizenId) {
        log.info("register.conflict cccd={}", maskCitizenId(citizenId));
        return ApiException.of(HttpStatus.CONFLICT, "MSG-E005");
    }

    // CCCD là dữ liệu cá nhân: log chỉ giữ 4 số cuối để đối soát.
    static String maskCitizenId(String cccd) {
        return "********" + cccd.substring(cccd.length() - 4);
    }

    @Transactional(readOnly = true)
    public NguoiDungInfo me() {
        return users.findById(CurrentUser.id()).map(NguoiDungInfo::of)
                .orElseThrow(() -> ApiException.unauthorized("Tài khoản không còn tồn tại"));
    }

    private Map<String, String> validate(RegisterRequest r) {
        Map<String, String> f = new LinkedHashMap<>();
        if (kiemTraBatBuoc(f, "fullName", r.fullName())) kiemTraDoDai(f, "fullName", r.fullName(), HO_TEN_TOI_DA);
        if (kiemTraBatBuoc(f, "citizenId", r.citizenId())) {
            kiemTraDinhDang(f, "citizenId", r.citizenId(), DINH_DANG_CCCD);
        }
        if (kiemTraBatBuoc(f, "phone", r.phone())) kiemTraDinhDang(f, "phone", r.phone(), DINH_DANG_SO_DIEN_THOAI);
        if (kiemTraBatBuoc(f, "email", r.email()) && kiemTraDoDai(f, "email", r.email(), EMAIL_TOI_DA)) {
            kiemTraDinhDang(f, "email", r.email(), DINH_DANG_EMAIL);
        }
        if (kiemTraBatBuoc(f, "password", r.password()) && (!DINH_DANG_MAT_KHAU.matcher(r.password()).matches()
                || r.password().getBytes(StandardCharsets.UTF_8).length > MAT_KHAU_TOI_DA_BYTE)) {
            put(f, "password", "MSG-E003");
        }
        checkPlace(f, "provinceCode", r.provinceCode(), r.provinceName());
        checkPlace(f, "wardCode", r.wardCode(), r.wardName());
        if (kiemTraBatBuoc(f, "addressDetail", r.addressDetail())) {
            kiemTraDoDai(f, "addressDetail", r.addressDetail(), DIA_CHI_TOI_DA);
        }
        return f;
    }

    private boolean kiemTraBatBuoc(Map<String, String> f, String field, String value) {
        if (isBlank(value)) put(f, field, "MSG-E001");
        return !f.containsKey(field);
    }

    private boolean kiemTraDoDai(Map<String, String> f, String field, String value, int max) {
        if (value.length() > max) put(f, field, "MSG-E007", max);
        return !f.containsKey(field);
    }

    private void kiemTraDinhDang(Map<String, String> f, String field, String value, Pattern pattern) {
        if (!pattern.matcher(value).matches()) put(f, field, "MSG-E002");
    }

    private void checkPlace(Map<String, String> f, String field, Integer code, String name) {
        if (code == null || isBlank(name)) put(f, field, "MSG-E008");
        else if (code <= 0) put(f, field, "MSG-E002");
        else kiemTraDoDai(f, field, name, TEN_TINH_XA_TOI_DA);
    }

    // {0} luôn là tên trường, lấy từ khóa field.* trong messages.properties.
    private void put(Map<String, String> f, String field, String code, Object... args) {
        String label = messages.getMessage("field." + field, null, VI);
        f.put(field, messages.getMessage(code, Stream.concat(Stream.of(label), Stream.of(args)).toArray(), VI));
    }

    private static boolean isBlank(String s) { return s == null || s.isEmpty(); }

    public record LoginResult(JwtService.IssuedToken token, NguoiDungInfo user) {}
}
