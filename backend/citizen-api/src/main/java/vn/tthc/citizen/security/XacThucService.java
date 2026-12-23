/* Đăng nhập, đăng ký tài khoản công dân và lấy thông tin người dùng hiện tại. */
package vn.tthc.citizen.security;

import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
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

    private final NguoiDungRepository nguoiDungRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final MessageSource messages;

    public XacThucService(NguoiDungRepository nguoiDungRepository, PasswordEncoder passwordEncoder, JwtService jwtService,
                          MessageSource messages) {
        this.nguoiDungRepository = nguoiDungRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.messages = messages;
    }

    @Transactional(readOnly = true)
    public LoginResult dangNhap(String tenDangNhap, String matKhau, Set<VaiTro> vaiTroChoPhep) {
        Map<String, String> loiTruong = new LinkedHashMap<>();
        if (tenDangNhap == null || tenDangNhap.isBlank()) themLoi(loiTruong, "username", "MSG-E001");
        if (matKhau == null || matKhau.isBlank()) themLoi(loiTruong, "password", "MSG-E001");
        if (!loiTruong.isEmpty()) throw ApiException.duLieuKhongHopLe(loiTruong);

        NguoiDung nguoiDung = nguoiDungRepository.findByTenDangNhap(tenDangNhap.trim().toLowerCase(Locale.ROOT))
                .filter(u -> passwordEncoder.matches(matKhau, u.getMatKhauBam()))
                .orElseThrow(() -> ApiException.chuaXacThuc("Sai tên đăng nhập hoặc mật khẩu"));
        if (!vaiTroChoPhep.contains(nguoiDung.getVaiTro())) {
            throw ApiException.khongCoQuyen("Tài khoản không có quyền truy cập phân hệ này");
        }
        if (nguoiDung.getTrangThai() == NguoiDungStatus.PENDING) {
            log.info("login.blocked userId={} status=PENDING", nguoiDung.getMaNguoiDung());
            throw ApiException.tao(HttpStatus.FORBIDDEN, "MSG-E017");
        }
        if (nguoiDung.getTrangThai() == NguoiDungStatus.REJECTED) {
            log.info("login.blocked userId={} status=REJECTED", nguoiDung.getMaNguoiDung());
            throw ApiException.tao(HttpStatus.FORBIDDEN, "MSG-E018", nguoiDung.getGhiChuDuyet());
        }
        return new LoginResult(jwtService.phatHanh(nguoiDung), NguoiDungInfo.tuNguoiDung(nguoiDung));
    }

    @Transactional(timeout = 3)
    public NguoiDungInfo dangKy(RegisterRequest req) {
        Map<String, String> loiTruong = kiemTraDuLieu(req);
        if (!loiTruong.isEmpty()) throw ApiException.duLieuKhongHopLe(loiTruong);
        if (nguoiDungRepository.existsBySoCanCuocCongDanOrTenDangNhapOrEmailIgnoreCase(
                req.citizenId(), req.citizenId(), req.email())) {
            throw taoLoiTrungTaiKhoan(req.citizenId());
        }
        NguoiDung nguoiDung = new NguoiDung(
                req.citizenId(), passwordEncoder.encode(req.password()), req.fullName(), VaiTro.CITIZEN);
        nguoiDung.setSoCanCuocCongDan(req.citizenId());
        nguoiDung.setTrangThai(NguoiDungStatus.PENDING);
        nguoiDung.setEmail(req.email());
        nguoiDung.setSoDienThoai(req.phone());
        nguoiDung.setDiaChi(req.provinceCode(), req.provinceName(), req.wardCode(), req.wardName(), req.addressDetail());
        try {
            nguoiDungRepository.saveAndFlush(nguoiDung);
        } catch (DataIntegrityViolationException e) {
            // 23505 = trùng khóa; lỗi dữ liệu khác để ApiExceptionHandler ghi log và trả 500.
            if (e.getMostSpecificCause() instanceof SQLException loiSql && "23505".equals(loiSql.getSQLState())) {
                throw taoLoiTrungTaiKhoan(req.citizenId());
            }
            throw e;
        }
        log.info("register.success userId={}", nguoiDung.getMaNguoiDung());
        return NguoiDungInfo.tuNguoiDung(nguoiDung);
    }

    private ApiException taoLoiTrungTaiKhoan(String soCanCuocCongDan) {
        log.info("register.conflict cccd={}", cheSoCanCuocCongDan(soCanCuocCongDan));
        return ApiException.tao(HttpStatus.CONFLICT, "MSG-E005");
    }

    // CCCD là dữ liệu cá nhân: log chỉ giữ 4 số cuối để đối soát.
    static String cheSoCanCuocCongDan(String cccd) {
        return "********" + cccd.substring(cccd.length() - 4);
    }

    @Transactional(readOnly = true)
    public NguoiDungInfo layThongTinCaNhan() {
        return nguoiDungRepository.findById(CurrentUser.layMaNguoiDung()).map(NguoiDungInfo::tuNguoiDung)
                .orElseThrow(() -> ApiException.chuaXacThuc("Tài khoản không còn tồn tại"));
    }

    private Map<String, String> kiemTraDuLieu(RegisterRequest r) {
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
            themLoi(f, "password", "MSG-E003");
        }
        kiemTraDiaDanh(f, "provinceCode", r.provinceCode(), r.provinceName());
        kiemTraDiaDanh(f, "wardCode", r.wardCode(), r.wardName());
        if (kiemTraBatBuoc(f, "addressDetail", r.addressDetail())) {
            kiemTraDoDai(f, "addressDetail", r.addressDetail(), DIA_CHI_TOI_DA);
        }
        return f;
    }

    private boolean kiemTraBatBuoc(Map<String, String> f, String truong, String giaTri) {
        if (laRong(giaTri)) themLoi(f, truong, "MSG-E001");
        return !f.containsKey(truong);
    }

    private boolean kiemTraDoDai(Map<String, String> f, String truong, String giaTri, int toiDa) {
        if (giaTri.length() > toiDa) themLoi(f, truong, "MSG-E007", toiDa);
        return !f.containsKey(truong);
    }

    private void kiemTraDinhDang(Map<String, String> f, String truong, String giaTri, Pattern dinhDang) {
        if (!dinhDang.matcher(giaTri).matches()) themLoi(f, truong, "MSG-E002");
    }

    private void kiemTraDiaDanh(Map<String, String> f, String truong, Integer ma, String ten) {
        if (ma == null || laRong(ten)) themLoi(f, truong, "MSG-E008");
        else if (ma <= 0) themLoi(f, truong, "MSG-E002");
        else kiemTraDoDai(f, truong, ten, TEN_TINH_XA_TOI_DA);
    }

    // {0} luôn là tên trường, lấy từ khóa field.* trong messages.properties.
    private void themLoi(Map<String, String> f, String truong, String maThongBao, Object... thamSo) {
        String nhan = messages.getMessage("field." + truong, null, VI);
        f.put(truong, messages.getMessage(maThongBao, Stream.concat(Stream.of(nhan), Stream.of(thamSo)).toArray(), VI));
    }

    private static boolean laRong(String s) { return s == null || s.isEmpty(); }

    public record LoginResult(JwtService.IssuedToken token, NguoiDungInfo user) {}
}
