/** Đăng nhập và lấy thông tin cán bộ/quản trị viên hiện tại. */
package vn.tthc.officer.security;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.MessageSource;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.tthc.officer.domain.NguoiDung;
import vn.tthc.officer.domain.TrangThaiNguoiDung;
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
    private final TokenLamMoiService tokenLamMoiService;
    private final MessageSource messages;
    private final String matKhauBamGia;

    public XacThucService(NguoiDungRepository nguoiDungRepository, PasswordEncoder passwordEncoder,
                          JwtService jwtService, TokenLamMoiService tokenLamMoiService, MessageSource messages) {
        this.nguoiDungRepository = nguoiDungRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.tokenLamMoiService = tokenLamMoiService;
        this.messages = messages;
        this.matKhauBamGia = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    // Không @Transactional: lần sai phải được lưu dù trả 401, và không giữ kết nối CSDL trong lúc chạy BCrypt.
    public PhienDangNhap dangNhap(String tenDangNhap, String matKhau, Set<VaiTro> vaiTroChoPhep) {
        Map<String, String> loiTruong = new LinkedHashMap<>();
        if (tenDangNhap == null || tenDangNhap.isBlank()) {
            loiTruong.put("tenDangNhap", messages.getMessage("MSG-E001", new Object[] {"Tên đăng nhập"}, VI));
        }
        if (matKhau == null || matKhau.isBlank()) {
            loiTruong.put("matKhau", messages.getMessage("MSG-E001", new Object[] {"Mật khẩu"}, VI));
        }
        if (!loiTruong.isEmpty()) throw ApiException.duLieuKhongHopLe(loiTruong);

        NguoiDung nguoiDung = nguoiDungRepository.findByTenDangNhap(tenDangNhap.trim().toLowerCase(Locale.ROOT))
                .orElse(null);
        if (nguoiDung != null && nguoiDungRepository.tinhLanDangNhapSai(nguoiDung.getMaNguoiDung()) == 0) {
            log.warn("login.locked userId={}", nguoiDung.getMaNguoiDung());
            throw ApiException.tao(HttpStatus.TOO_MANY_REQUESTS, "MSG-E031");
        }
        // Tên đăng nhập không tồn tại vẫn chạy BCrypt để thời gian trả lời không lộ tài khoản nào có thật.
        boolean dungMatKhau = passwordEncoder.matches(matKhau, nguoiDung == null ? matKhauBamGia : nguoiDung.getMatKhauBam());
        if (nguoiDung == null || !dungMatKhau) throw ApiException.chuaXacThuc("Sai tên đăng nhập hoặc mật khẩu");
        nguoiDungRepository.xoaLanDangNhapSai(nguoiDung.getMaNguoiDung());
        if (!vaiTroChoPhep.contains(nguoiDung.getVaiTro())) {
            throw ApiException.khongCoQuyen("Tài khoản không có quyền truy cập phân hệ này");
        }
        if (nguoiDung.getTrangThai() != TrangThaiNguoiDung.ACTIVE) {
            log.info("login.blocked userId={} status={}", nguoiDung.getMaNguoiDung(), nguoiDung.getTrangThai());
            throw ApiException.khongCoQuyen("Tài khoản không hoạt động");
        }
        return new PhienDangNhap(jwtService.phatHanh(nguoiDung), tokenLamMoiService.phatHanh(nguoiDung.getMaNguoiDung()),
                ThongTinNguoiDung.tuNguoiDung(nguoiDung));
    }

    // noRollbackFor: phiên bị thu hồi vì dùng lại token cũ phải được lưu dù trả 401.
    @Transactional(noRollbackFor = ApiException.class)
    public PhienDangNhap lamMoi(String tokenLamMoi, Set<VaiTro> vaiTroChoPhep) {
        TokenLamMoiService.KetQuaDoi ketQua = tokenLamMoiService.doi(tokenLamMoi).orElseThrow(XacThucService::hetPhien);
        NguoiDung nguoiDung = nguoiDungRepository.findById(ketQua.maNguoiDung())
                .filter(u -> u.getTrangThai() == TrangThaiNguoiDung.ACTIVE && vaiTroChoPhep.contains(u.getVaiTro()))
                .orElseThrow(XacThucService::hetPhien);
        return new PhienDangNhap(jwtService.phatHanh(nguoiDung), ketQua.tokenMoi(), ThongTinNguoiDung.tuNguoiDung(nguoiDung));
    }

    @Transactional
    public void dangXuat(String tokenLamMoi) { tokenLamMoiService.thuHoi(tokenLamMoi); }

    private static ApiException hetPhien() { return ApiException.chuaXacThuc("Phiên đăng nhập đã hết hạn."); }

    @Transactional(readOnly = true)
    public ThongTinNguoiDung layThongTinCaNhan() {
        return nguoiDungRepository.findById(CurrentUser.layMaNguoiDung()).map(ThongTinNguoiDung::tuNguoiDung)
                .orElseThrow(() -> ApiException.chuaXacThuc("Tài khoản không còn tồn tại"));
    }

    /** tokenLamMoi là null khi một request khác vừa đổi token này. */
    public record PhienDangNhap(JwtService.IssuedToken token, JwtService.IssuedToken tokenLamMoi,
                                ThongTinNguoiDung nguoiDung) {}
}
