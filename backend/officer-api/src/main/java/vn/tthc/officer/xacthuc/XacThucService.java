/** Đăng nhập và lấy thông tin cán bộ/quản trị viên hiện tại. */
package vn.tthc.officer.xacthuc;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.MessageSource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.tthc.officer.common.CurrentUser;
import vn.tthc.officer.nhatky.DongNhatKy;
import vn.tthc.officer.taikhoan.NguoiDung;
import vn.tthc.officer.nhatky.ThaoTac;
import vn.tthc.officer.taikhoan.TrangThaiNguoiDung;
import vn.tthc.officer.taikhoan.VaiTro;
import vn.tthc.officer.taikhoan.NguoiDungRepository;
import vn.tthc.officer.nhatky.NhatKyThaoTacService;
import vn.tthc.officer.common.ApiException;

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
    private final NhatKyThaoTacService nhatKy;

    public XacThucService(NguoiDungRepository nguoiDungRepository, PasswordEncoder passwordEncoder,
                          JwtService jwtService, TokenLamMoiService tokenLamMoiService, MessageSource messages,
                          NhatKyThaoTacService nhatKy) {
        this.nguoiDungRepository = nguoiDungRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.tokenLamMoiService = tokenLamMoiService;
        this.messages = messages;
        this.matKhauBamGia = passwordEncoder.encode(UUID.randomUUID().toString());
        this.nhatKy = nhatKy;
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
            ghiDangNhap(ThaoTac.LOGIN_BLOCKED, nguoiDung.getMaNguoiDung(), "LOCKED");
            throw ApiException.tao(HttpStatus.TOO_MANY_REQUESTS, "MSG-E037");
        }
        // Tên đăng nhập không tồn tại vẫn chạy BCrypt để thời gian trả lời không lộ tài khoản nào có thật.
        boolean dungMatKhau = passwordEncoder.matches(matKhau, nguoiDung == null ? matKhauBamGia : nguoiDung.getMatKhauBam());
        if (nguoiDung == null || !dungMatKhau) {
            // F-CM-007 bước 1.1: không đưa tên đăng nhập vào nhật ký.
            ghiDangNhap(ThaoTac.LOGIN_FAILED, nguoiDung == null ? null : nguoiDung.getMaNguoiDung(), null);
            throw ApiException.chuaXacThuc("Sai tên đăng nhập hoặc mật khẩu");
        }
        nguoiDungRepository.xoaLanDangNhapSai(nguoiDung.getMaNguoiDung());
        if (!vaiTroChoPhep.contains(nguoiDung.getVaiTro())) {
            ghiDangNhap(ThaoTac.LOGIN_BLOCKED, nguoiDung.getMaNguoiDung(), "WRONG_ROLE");
            throw ApiException.khongCoQuyen("Tài khoản không có quyền truy cập phân hệ này");
        }
        if (nguoiDung.getTrangThai() != TrangThaiNguoiDung.ACTIVE) {
            log.info("login.blocked userId={} status={}", nguoiDung.getMaNguoiDung(), nguoiDung.getTrangThai());
            ghiDangNhap(ThaoTac.LOGIN_BLOCKED, nguoiDung.getMaNguoiDung(), nguoiDung.getTrangThai().name());
            throw ApiException.khongCoQuyen("Tài khoản không hoạt động");
        }
        JwtService.IssuedToken tokenLamMoi = tokenLamMoiService
                .phatHanh(nguoiDung.getMaNguoiDung(), nguoiDung.getMatKhauBam())
                .orElseThrow(() -> ApiException.chuaXacThuc("Sai tên đăng nhập hoặc mật khẩu"));
        return new PhienDangNhap(jwtService.phatHanh(nguoiDung), tokenLamMoi, ThongTinNguoiDung.tuNguoiDung(nguoiDung));
    }

    private void ghiDangNhap(ThaoTac thaoTac, UUID idTaiKhoan, String chiTiet) {
        nhatKy.ghiSau(DongNhatKy.veTaiKhoan(thaoTac, null, idTaiKhoan, chiTiet));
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

    @Transactional(timeout = 3)
    public ThongTinNguoiDung suaThongTin(String email, String soDienThoai) {
        String emailMoi = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
        String soMoi = soDienThoai == null ? "" : soDienThoai.trim();
        Map<String, String> loi = new LinkedHashMap<>();
        if (emailMoi.isEmpty()) themLoi(loi, "email", "MSG-E001");
        else if (emailMoi.length() > 150) themLoi(loi, "email", "MSG-E007", 150);
        else if (!emailMoi.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")) themLoi(loi, "email", "MSG-E002");
        if (soMoi.isEmpty()) themLoi(loi, "soDienThoai", "MSG-E001");
        else if (!soMoi.matches("0[0-9]{9}")) themLoi(loi, "soDienThoai", "MSG-E002");
        if (!loi.isEmpty()) throw ApiException.duLieuKhongHopLe(loi);

        NguoiDung nguoiDung = layTaiKhoan();
        UUID id = nguoiDung.getMaNguoiDung();
        List<String> daDoi = new ArrayList<>();
        if (!emailMoi.equals(nguoiDung.getEmail())) daDoi.add("email");
        if (!soMoi.equals(nguoiDung.getSoDienThoai())) daDoi.add("soDienThoai");
        if (daDoi.isEmpty()) return ThongTinNguoiDung.tuNguoiDung(nguoiDung);
        nguoiDung.suaLienHe(emailMoi, soMoi);
        try {
            nguoiDungRepository.saveAndFlush(nguoiDung);
        } catch (DataIntegrityViolationException e) {
            // Unique index trên lower(EMAIL) là nơi duy nhất kiểm tra trùng, nên hai request cùng lúc không lọt được.
            if (e.getMostSpecificCause() instanceof SQLException loiSql && "23505".equals(loiSql.getSQLState())) {
                throw ApiException.tao(HttpStatus.CONFLICT, "MSG-E022");
            }
            throw e;
        }
        nhatKy.ghiNgay(List.of(DongNhatKy.veTaiKhoan(ThaoTac.PROFILE_UPDATE, id, id, String.join(",", daDoi))));
        log.info("profile.updated userId={}", id);
        return ThongTinNguoiDung.tuNguoiDung(nguoiDung);
    }

    // noRollbackFor: lần nhập sai mật khẩu hiện tại phải được lưu để tính khóa.
    @Transactional(timeout = 5, noRollbackFor = ApiException.class)
    public void doiMatKhau(String matKhauHienTai, String matKhauMoi) {
        Map<String, String> loi = new LinkedHashMap<>();
        if (matKhauHienTai == null || matKhauHienTai.isEmpty()) themLoi(loi, "matKhauHienTai", "MSG-E001");
        if (matKhauMoi == null || matKhauMoi.isEmpty()) themLoi(loi, "matKhauMoi", "MSG-E001");
        // Chỉ nhận ASCII (không dấu) nên 72 ký tự cũng là 72 byte, giới hạn của BCrypt.
        else if (!matKhauMoi.matches("(?=.*[a-z])(?=.*[A-Z])(?=.*[0-9])[ -~]{8,72}")) themLoi(loi, "matKhauMoi", "MSG-E003");
        if (!loi.isEmpty()) throw ApiException.duLieuKhongHopLe(loi);

        NguoiDung nguoiDung = layTaiKhoan();
        UUID id = nguoiDung.getMaNguoiDung();
        // Dùng chung bộ đếm với đăng nhập: có access token cũng không dò được mật khẩu quá 5 lần.
        if (nguoiDungRepository.tinhLanDangNhapSai(id) == 0) throw ApiException.tao(HttpStatus.TOO_MANY_REQUESTS, "MSG-E037");
        if (!passwordEncoder.matches(matKhauHienTai, nguoiDung.getMatKhauBam())) {
            themLoi(loi, "matKhauHienTai", "MSG-E023");
            throw ApiException.duLieuKhongHopLe(loi);
        }
        nguoiDungRepository.xoaLanDangNhapSai(id);
        if (matKhauMoi.equals(matKhauHienTai)) {
            themLoi(loi, "matKhauMoi", "MSG-E024");
            throw ApiException.duLieuKhongHopLe(loi);
        }
        nguoiDung.doiMatKhau(passwordEncoder.encode(matKhauMoi));
        nguoiDungRepository.saveAndFlush(nguoiDung);
        tokenLamMoiService.thuHoiTatCa(id);
        nhatKy.ghiNgay(List.of(DongNhatKy.veTaiKhoan(ThaoTac.PASSWORD_CHANGE, id, id, null)));
        log.info("password.changed userId={}", id);
    }

    private NguoiDung layTaiKhoan() {
        return nguoiDungRepository.khoaTheoMa(CurrentUser.layMaNguoiDung())
                .filter(u -> u.getTrangThai() == TrangThaiNguoiDung.ACTIVE)
                .orElseThrow(() -> ApiException.chuaXacThuc("Tài khoản không còn tồn tại"));
    }

    // {0} luôn là tên trường, lấy từ khóa field.* trong messages.properties.
    private void themLoi(Map<String, String> loi, String truong, String maThongBao, Object... thamSo) {
        String nhan = messages.getMessage("field." + truong, null, VI);
        loi.put(truong, messages.getMessage(maThongBao, Stream.concat(Stream.of(nhan), Stream.of(thamSo)).toArray(), VI));
    }

    /** tokenLamMoi là null khi một request khác vừa đổi token này. */
    public record PhienDangNhap(JwtService.IssuedToken token, JwtService.IssuedToken tokenLamMoi,
                                ThongTinNguoiDung nguoiDung) {}
}
