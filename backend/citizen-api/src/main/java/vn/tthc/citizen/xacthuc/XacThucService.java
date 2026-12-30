/* Đăng nhập, đăng ký tài khoản công dân và lấy thông tin người dùng hiện tại. */
package vn.tthc.citizen.xacthuc;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.MessageSource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import vn.tthc.citizen.nhatky.DongNhatKy;
import vn.tthc.citizen.taikhoan.NguoiDung;
import vn.tthc.citizen.nhatky.ThaoTac;
import vn.tthc.citizen.taikhoan.TrangThaiNguoiDung;
import vn.tthc.citizen.taikhoan.VaiTro;
import vn.tthc.citizen.taikhoan.NguoiDungRepository;
import vn.tthc.citizen.nhatky.NhatKyThaoTacService;
import vn.tthc.citizen.common.ApiException;
import vn.tthc.citizen.xacthuc.XacThucDtos.YeuCauDangKy;

@Service
public class XacThucService {

    private static final Logger log = LoggerFactory.getLogger(XacThucService.class);
    private static final Locale VI = Locale.forLanguageTag("vi");
    private static final Pattern DINH_DANG_CCCD = Pattern.compile("^[0-9]{12}$");
    private static final Pattern DINH_DANG_SO_DIEN_THOAI = Pattern.compile("^0[0-9]{9}$");
    private static final Pattern DINH_DANG_EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    // Chỉ nhận ASCII (không dấu) nên 72 ký tự cũng là 72 byte, giới hạn của BCrypt.
    private static final Pattern DINH_DANG_MAT_KHAU = Pattern.compile("^(?=.*[a-z])(?=.*[A-Z])(?=.*[0-9])[ -~]{8,72}$");
    private static final int HO_TEN_TOI_DA = 150;
    private static final int EMAIL_TOI_DA = 150;
    private static final int TEN_TINH_XA_TOI_DA = 100;
    private static final int DIA_CHI_TOI_DA = 255;

    private final NguoiDungRepository nguoiDungRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final TokenLamMoiService tokenLamMoiService;
    private final MessageSource messages;
    private final String matKhauBamGia;
    private final NhatKyThaoTacService nhatKy;
    private final TransactionTemplate giaoDich;

    public XacThucService(NguoiDungRepository nguoiDungRepository, PasswordEncoder passwordEncoder, JwtService jwtService, TokenLamMoiService tokenLamMoiService,
                          MessageSource messages,
                          NhatKyThaoTacService nhatKy, PlatformTransactionManager quanLyGiaoDich) {
        this.nguoiDungRepository = nguoiDungRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.tokenLamMoiService = tokenLamMoiService;
        this.messages = messages;
        this.matKhauBamGia = passwordEncoder.encode(UUID.randomUUID().toString());
        this.nhatKy = nhatKy;
        this.giaoDich = new TransactionTemplate(quanLyGiaoDich);
        this.giaoDich.setTimeout(5);
    }

    // Không @Transactional: lần sai phải được lưu dù trả 401, và không giữ kết nối CSDL trong lúc chạy BCrypt.
    public PhienDangNhap dangNhap(String tenDangNhap, String matKhau, Set<VaiTro> vaiTroChoPhep) {
        Map<String, String> loiTruong = new LinkedHashMap<>();
        if (tenDangNhap == null || tenDangNhap.isBlank()) themLoi(loiTruong, "tenDangNhap", "MSG-E001");
        if (matKhau == null || matKhau.isBlank()) themLoi(loiTruong, "matKhau", "MSG-E001");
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
        if (nguoiDung.getTrangThai() == TrangThaiNguoiDung.PENDING) {
            log.info("login.blocked userId={} status=PENDING", nguoiDung.getMaNguoiDung());
            ghiDangNhap(ThaoTac.LOGIN_BLOCKED, nguoiDung.getMaNguoiDung(), "PENDING");
            throw ApiException.tao(HttpStatus.FORBIDDEN, "MSG-E017");
        }
        if (nguoiDung.getTrangThai() == TrangThaiNguoiDung.REJECTED) {
            log.info("login.blocked userId={} status=REJECTED", nguoiDung.getMaNguoiDung());
            ghiDangNhap(ThaoTac.LOGIN_BLOCKED, nguoiDung.getMaNguoiDung(), "REJECTED");
            throw ApiException.tao(HttpStatus.FORBIDDEN, "MSG-E018", nguoiDung.getGhiChuDuyet());
        }
        if (nguoiDung.getTrangThai() != TrangThaiNguoiDung.ACTIVE) {
            ghiDangNhap(ThaoTac.LOGIN_BLOCKED, nguoiDung.getMaNguoiDung(), nguoiDung.getTrangThai().name());
            throw ApiException.khongCoQuyen("Tài khoản không hoạt động");
        }
        return new PhienDangNhap(jwtService.phatHanh(nguoiDung), tokenLamMoiService.phatHanh(nguoiDung.getMaNguoiDung()),
                ThongTinNguoiDung.tuNguoiDung(nguoiDung));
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

    // BCrypt chạy trước giao dịch để không giữ kết nối CSDL trong lúc băm mật khẩu.
    public ThongTinNguoiDung dangKy(YeuCauDangKy yeuCau) {
        Map<String, String> loiTruong = kiemTraDuLieu(yeuCau);
        if (!loiTruong.isEmpty()) throw ApiException.duLieuKhongHopLe(loiTruong);
        String matKhauBam = passwordEncoder.encode(yeuCau.matKhau());
        return giaoDich.execute(t -> luuDangKy(yeuCau, matKhauBam));
    }

    private ThongTinNguoiDung luuDangKy(YeuCauDangKy yeuCau, String matKhauBam) {
        // Tài khoản bị từ chối không được giữ CCCD, email của người khác: nhả email, dùng lại dòng cùng CCCD.
        List<NguoiDung> danhSachBiTuChoi = nguoiDungRepository.khoaTaiKhoanBiTuChoi(yeuCau.soCccd(), yeuCau.email());
        danhSachBiTuChoi.forEach(u -> u.setEmail(null));
        nguoiDungRepository.flush();
        NguoiDung nguoiDung = danhSachBiTuChoi.stream()
                .filter(u -> yeuCau.soCccd().equals(u.getSoCanCuocCongDan())).findFirst().orElse(null);
        String cccdMoi = nguoiDung == null ? yeuCau.soCccd() : null;
        if (nguoiDungRepository.existsBySoCanCuocCongDanOrTenDangNhapOrEmailIgnoreCase(cccdMoi, cccdMoi, yeuCau.email())) {
            throw taoLoiTrungTaiKhoan(yeuCau.soCccd());
        }
        if (nguoiDung == null) {
            nguoiDung = new NguoiDung(yeuCau.soCccd(), matKhauBam, yeuCau.hoTen(), VaiTro.CITIZEN);
            nguoiDung.setSoCanCuocCongDan(yeuCau.soCccd());
            nguoiDung.setTrangThai(TrangThaiNguoiDung.PENDING);
        } else {
            nguoiDung.dangKyLai(matKhauBam, yeuCau.hoTen());
        }
        nguoiDung.setEmail(yeuCau.email());
        nguoiDung.setSoDienThoai(yeuCau.soDienThoai());
        nguoiDung.setDiaChi(yeuCau.maTinh(), yeuCau.tenTinh(), yeuCau.maXa(), yeuCau.tenXa(), yeuCau.diaChiChiTiet());
        try {
            nguoiDungRepository.saveAndFlush(nguoiDung);
        } catch (DataIntegrityViolationException e) {
            // 23505 = trùng khóa; lỗi dữ liệu khác để ApiExceptionHandler ghi log và trả 500.
            if (e.getMostSpecificCause() instanceof SQLException loiSql && "23505".equals(loiSql.getSQLState())) {
                throw taoLoiTrungTaiKhoan(yeuCau.soCccd());
            }
            throw e;
        }
        log.info("register.success userId={}", nguoiDung.getMaNguoiDung());
        return ThongTinNguoiDung.tuNguoiDung(nguoiDung);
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
    public ThongTinNguoiDung layThongTinCaNhan() {
        return nguoiDungRepository.findById(CurrentUser.layMaNguoiDung()).map(ThongTinNguoiDung::tuNguoiDung)
                .orElseThrow(() -> ApiException.chuaXacThuc("Tài khoản không còn tồn tại"));
    }

    private Map<String, String> kiemTraDuLieu(YeuCauDangKy r) {
        Map<String, String> f = new LinkedHashMap<>();
        if (kiemTraBatBuoc(f, "hoTen", r.hoTen())) kiemTraDoDai(f, "hoTen", r.hoTen(), HO_TEN_TOI_DA);
        if (kiemTraBatBuoc(f, "soCccd", r.soCccd())) {
            kiemTraDinhDang(f, "soCccd", r.soCccd(), DINH_DANG_CCCD);
        }
        if (kiemTraBatBuoc(f, "soDienThoai", r.soDienThoai())) {
            kiemTraDinhDang(f, "soDienThoai", r.soDienThoai(), DINH_DANG_SO_DIEN_THOAI);
        }
        if (kiemTraBatBuoc(f, "email", r.email()) && kiemTraDoDai(f, "email", r.email(), EMAIL_TOI_DA)) {
            kiemTraDinhDang(f, "email", r.email(), DINH_DANG_EMAIL);
        }
        if (kiemTraBatBuoc(f, "matKhau", r.matKhau()) && !DINH_DANG_MAT_KHAU.matcher(r.matKhau()).matches()) {
            themLoi(f, "matKhau", "MSG-E003");
        }
        kiemTraDiaDanh(f, "maTinh", r.maTinh(), r.tenTinh());
        kiemTraDiaDanh(f, "maXa", r.maXa(), r.tenXa());
        if (kiemTraBatBuoc(f, "diaChiChiTiet", r.diaChiChiTiet())) {
            kiemTraDoDai(f, "diaChiChiTiet", r.diaChiChiTiet(), DIA_CHI_TOI_DA);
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

    // Không @Transactional: lần sai được lưu ngay, và không giữ kết nối hay khóa dòng trong lúc chạy BCrypt.
    public void doiMatKhau(String matKhauHienTai, String matKhauMoi) {
        Map<String, String> loi = new LinkedHashMap<>();
        if (matKhauHienTai == null || matKhauHienTai.isEmpty()) themLoi(loi, "matKhauHienTai", "MSG-E001");
        if (matKhauMoi == null || matKhauMoi.isEmpty()) themLoi(loi, "matKhauMoi", "MSG-E001");
        // Chỉ nhận ASCII (không dấu) nên 72 ký tự cũng là 72 byte, giới hạn của BCrypt.
        else if (!matKhauMoi.matches("(?=.*[a-z])(?=.*[A-Z])(?=.*[0-9])[ -~]{8,72}")) themLoi(loi, "matKhauMoi", "MSG-E003");
        if (!loi.isEmpty()) throw ApiException.duLieuKhongHopLe(loi);

        UUID id = CurrentUser.layMaNguoiDung();
        String matKhauBamCu = nguoiDungRepository.layMatKhauBamDangHoatDong(id)
                .orElseThrow(() -> ApiException.chuaXacThuc("Tài khoản không còn tồn tại"));
        // Dùng chung bộ đếm với đăng nhập: có access token cũng không dò được mật khẩu quá 5 lần.
        if (nguoiDungRepository.tinhLanDangNhapSai(id) == 0) throw ApiException.tao(HttpStatus.TOO_MANY_REQUESTS, "MSG-E037");
        if (!passwordEncoder.matches(matKhauHienTai, matKhauBamCu)) {
            themLoi(loi, "matKhauHienTai", "MSG-E023");
            throw ApiException.duLieuKhongHopLe(loi);
        }
        nguoiDungRepository.xoaLanDangNhapSai(id);
        if (matKhauMoi.equals(matKhauHienTai)) {
            themLoi(loi, "matKhauMoi", "MSG-E024");
            throw ApiException.duLieuKhongHopLe(loi);
        }
        String matKhauBamMoi = passwordEncoder.encode(matKhauMoi);
        giaoDich.executeWithoutResult(t -> {
            NguoiDung nguoiDung = layTaiKhoan();
            // Mật khẩu vừa bị request khác đổi thì mật khẩu hiện tại đã kiểm tra không còn đúng.
            if (!nguoiDung.getMatKhauBam().equals(matKhauBamCu)) {
                themLoi(loi, "matKhauHienTai", "MSG-E023");
                throw ApiException.duLieuKhongHopLe(loi);
            }
            nguoiDung.doiMatKhau(matKhauBamMoi);
            nguoiDungRepository.saveAndFlush(nguoiDung);
            tokenLamMoiService.thuHoiTatCa(id);
            nhatKy.ghiNgay(List.of(DongNhatKy.veTaiKhoan(ThaoTac.PASSWORD_CHANGE, id, id, null)));
        });
        log.info("password.changed userId={}", id);
    }

    private NguoiDung layTaiKhoan() {
        return nguoiDungRepository.khoaTheoMa(CurrentUser.layMaNguoiDung())
                .filter(u -> u.getTrangThai() == TrangThaiNguoiDung.ACTIVE)
                .orElseThrow(() -> ApiException.chuaXacThuc("Tài khoản không còn tồn tại"));
    }

    /** tokenLamMoi là null khi một request khác vừa đổi token này. */
    public record PhienDangNhap(JwtService.IssuedToken token, JwtService.IssuedToken tokenLamMoi,
                                ThongTinNguoiDung nguoiDung) {}
}
