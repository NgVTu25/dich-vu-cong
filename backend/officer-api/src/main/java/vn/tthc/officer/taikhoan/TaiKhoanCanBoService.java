/** Nghiệp vụ quản trị tài khoản cán bộ (F-OFF-008). */
package vn.tthc.officer.taikhoan;

import static vn.tthc.officer.common.DocCot.layThoiDiem;

import java.sql.Array;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.context.MessageSource;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.tthc.officer.common.ApiException;
import vn.tthc.officer.common.CurrentUser;
import vn.tthc.officer.common.KetQuaTrang;
import vn.tthc.officer.common.Params;
import vn.tthc.officer.nhatky.DongNhatKy;
import vn.tthc.officer.nhatky.NhatKyThaoTacService;
import vn.tthc.officer.nhatky.ThaoTac;

@Service
public class TaiKhoanCanBoService {

    // Bắt đầu bằng chữ cái để không chiếm số CCCD, là tên đăng nhập của người dân.
    private static final Pattern DINH_DANG_TEN_DANG_NHAP = Pattern.compile("^[a-z][a-z0-9._]{2,63}$");
    // Phải giống quy tắc đăng ký người dân (citizen-api XacThucService).
    private static final Pattern DINH_DANG_MAT_KHAU = Pattern.compile("^(?=.*[a-z])(?=.*[A-Z])(?=.*[0-9])[ -~]{8,72}$");

    private final NamedParameterJdbcTemplate jdbc;
    private final PasswordEncoder passwordEncoder;
    private final NhatKyThaoTacService nhatKy;
    private final MessageSource messages;

    public TaiKhoanCanBoService(NamedParameterJdbcTemplate jdbc, PasswordEncoder passwordEncoder,
                                NhatKyThaoTacService nhatKy, MessageSource messages) {
        this.jdbc = jdbc;
        this.passwordEncoder = passwordEncoder;
        this.nhatKy = nhatKy;
        this.messages = messages;
    }

    public record TaiKhoanCanBo(UUID id, String tenDangNhap, String hoTen, String donVi, String trangThai,
                                Instant ngayTao, UUID idDonVi, String tenDonVi, List<String> linhVuc) {}

    @Transactional(readOnly = true, timeout = 5)
    public KetQuaTrang<TaiKhoanCanBo> layDanhSach(int trang, int kichThuoc) {
        Map<String, Object> thamSo = Map.of("kichThuoc", kichThuoc, "viTriBatDau", (long) trang * kichThuoc);
        List<TaiKhoanCanBo> danhSach = jdbc.query("""
                SELECT n.ID, n.TEN_DANG_NHAP, n.HO_TEN, n.DON_VI, n.TRANG_THAI, n.NGAY_TAO,
                       p.ID_DON_VI, p.TEN_DON_VI, p.LINH_VUC
                  FROM NGUOI_DUNG n
                  LEFT JOIN LATERAL (
                       SELECT c.ID_DON_VI, d.TEN_DON_VI, array_agg(c.LINH_VUC ORDER BY c.LINH_VUC) AS LINH_VUC
                         FROM CAN_BO_LINH_VUC c JOIN DON_VI d ON d.ID = c.ID_DON_VI
                        WHERE c.ID_CAN_BO = n.ID
                        GROUP BY c.ID_DON_VI, d.TEN_DON_VI) p ON TRUE
                 WHERE n.VAI_TRO = 'OFFICER'
                 ORDER BY n.NGAY_TAO DESC, n.ID
                 LIMIT :kichThuoc OFFSET :viTriBatDau""", thamSo, (rs, i) -> new TaiKhoanCanBo(
                rs.getObject("id", UUID.class), rs.getString("ten_dang_nhap"), rs.getString("ho_ten"),
                rs.getString("don_vi"), rs.getString("trang_thai"), layThoiDiem(rs, "ngay_tao"),
                rs.getObject("id_don_vi", UUID.class), rs.getString("ten_don_vi"), layMang(rs, "linh_vuc")));
        Long tongSo = jdbc.queryForObject("SELECT count(*) FROM NGUOI_DUNG WHERE VAI_TRO = 'OFFICER'",
                Map.of(), Long.class);
        return KetQuaTrang.tao(danhSach, trang, kichThuoc, tongSo == null ? 0 : tongSo);
    }

    @Transactional(timeout = 10)
    public void tao(String tenDangNhapTho, String hoTenTho, String donViTho, String matKhau) {
        String tenDangNhap = tenDangNhapTho == null ? "" : tenDangNhapTho.strip().toLowerCase(Locale.ROOT);
        String hoTen = hoTenTho == null ? "" : hoTenTho.strip();
        String donVi = donViTho == null ? "" : donViTho.strip();
        Map<String, String> loiTruong = new LinkedHashMap<>();
        if (tenDangNhap.isEmpty()) {
            themLoi(loiTruong, "tenDangNhap", "MSG-E001", "Tên đăng nhập");
        } else if (!DINH_DANG_TEN_DANG_NHAP.matcher(tenDangNhap).matches()) {
            themLoi(loiTruong, "tenDangNhap", "MSG-E002", "Tên đăng nhập");
        }
        if (hoTen.isEmpty()) {
            themLoi(loiTruong, "hoTen", "MSG-E001", "Họ và tên");
        } else if (hoTen.length() > 150) {
            themLoi(loiTruong, "hoTen", "MSG-E007", "Họ và tên", 150);
        }
        if (donVi.length() > 150) {
            themLoi(loiTruong, "donVi", "MSG-E007", "Đơn vị", 150);
        }
        kiemTraMatKhau(matKhau, loiTruong);
        if (!loiTruong.isEmpty()) {
            throw ApiException.duLieuKhongHopLe(loiTruong);
        }
        UUID id = UUID.randomUUID();
        UUID maQuanTri = CurrentUser.layMaNguoiDung();
        try {
            jdbc.update("""
                    INSERT INTO NGUOI_DUNG (ID, TEN_DANG_NHAP, MAT_KHAU_BAM, HO_TEN, VAI_TRO, DON_VI, TRANG_THAI,
                                            NGUOI_TAO, NGUOI_SUA)
                    VALUES (:id, :tenDangNhap, :matKhauBam, :hoTen, 'OFFICER', :donVi, 'ACTIVE', :maQuanTri, :maQuanTri)""",
                    new MapSqlParameterSource("id", id)
                            .addValue("tenDangNhap", tenDangNhap)
                            .addValue("matKhauBam", passwordEncoder.encode(matKhau))
                            .addValue("hoTen", hoTen)
                            .addValue("donVi", donVi.isEmpty() ? null : donVi)
                            .addValue("maQuanTri", maQuanTri));
        } catch (DuplicateKeyException e) {
            throw ApiException.tao(HttpStatus.CONFLICT, "MSG-E048");
        }
        ghiNhatKy(ThaoTac.ACCOUNT_CREATE, id);
    }

    @Transactional(timeout = 5)
    public void khoa(UUID id) {
        if (id.equals(CurrentUser.layMaNguoiDung())) {
            throw ApiException.tao(HttpStatus.CONFLICT, "MSG-E049");
        }
        doiTrangThai(id, TrangThaiNguoiDung.ACTIVE, TrangThaiNguoiDung.LOCKED);
        xoaPhien(id);
        ghiNhatKy(ThaoTac.ACCOUNT_LOCK, id);
    }

    @Transactional(timeout = 5)
    public void moKhoa(UUID id) {
        doiTrangThai(id, TrangThaiNguoiDung.LOCKED, TrangThaiNguoiDung.ACTIVE);
        // Mở khóa thì xóa luôn khóa tạm do đăng nhập sai, nếu không vẫn bị 429.
        jdbc.update("UPDATE NGUOI_DUNG SET SO_LAN_DANG_NHAP_SAI = 0, KHOA_DANG_NHAP_DEN = NULL WHERE ID = :id", Map.of("id", id));
        ghiNhatKy(ThaoTac.ACCOUNT_UNLOCK, id);
    }

    @Transactional(timeout = 10)
    public void datLaiMatKhau(UUID id, String matKhau) {
        Map<String, String> loiTruong = new LinkedHashMap<>();
        kiemTraMatKhau(matKhau, loiTruong);
        if (!loiTruong.isEmpty()) {
            throw ApiException.duLieuKhongHopLe(loiTruong);
        }
        int soDong = jdbc.update("""
                UPDATE NGUOI_DUNG
                   SET MAT_KHAU_BAM = :matKhauBam, SO_LAN_DANG_NHAP_SAI = 0, KHOA_DANG_NHAP_DEN = NULL,
                       NGAY_SUA = now(), NGUOI_SUA = :maQuanTri
                 WHERE ID = :id AND VAI_TRO = 'OFFICER'""",
                Map.of("id", id, "matKhauBam", passwordEncoder.encode(matKhau),
                        "maQuanTri", CurrentUser.layMaNguoiDung()));
        if (soDong == 0) {
            throw khongTimThay();
        }
        xoaPhien(id);
        ghiNhatKy(ThaoTac.PASSWORD_RESET, id);
    }

    private void doiTrangThai(UUID id, TrangThaiNguoiDung tu, TrangThaiNguoiDung sang) {
        int soDong = jdbc.update("""
                UPDATE NGUOI_DUNG SET TRANG_THAI = :sang, NGAY_SUA = now(), NGUOI_SUA = :maQuanTri
                 WHERE ID = :id AND VAI_TRO = 'OFFICER' AND TRANG_THAI = :tu""",
                Map.of("id", id, "tu", tu.name(), "sang", sang.name(), "maQuanTri", CurrentUser.layMaNguoiDung()));
        if (soDong > 0) {
            return;
        }
        Boolean laCanBo = jdbc.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM NGUOI_DUNG WHERE ID = :id AND VAI_TRO = 'OFFICER')",
                Map.of("id", id), Boolean.class);
        throw Boolean.TRUE.equals(laCanBo) ? ApiException.tao(HttpStatus.CONFLICT, "MSG-E050") : khongTimThay();
    }

    private void xoaPhien(UUID id) {
        jdbc.update("DELETE FROM PHIEN_DANG_NHAP WHERE ID_NGUOI_DUNG = :id", Map.of("id", id));
    }

    private void ghiNhatKy(ThaoTac thaoTac, UUID id) {
        nhatKy.ghiNgay(List.of(DongNhatKy.veTaiKhoan(thaoTac, CurrentUser.layMaNguoiDung(), id, null)));
    }

    private void kiemTraMatKhau(String matKhau, Map<String, String> loiTruong) {
        if (matKhau == null || matKhau.isEmpty()) {
            themLoi(loiTruong, "matKhau", "MSG-E001", "Mật khẩu");
        } else if (!DINH_DANG_MAT_KHAU.matcher(matKhau).matches()) {
            themLoi(loiTruong, "matKhau", "MSG-E003");
        }
    }

    private void themLoi(Map<String, String> loiTruong, String truong, String ma, Object... thamSo) {
        loiTruong.put(truong, messages.getMessage(ma, thamSo, Params.VI));
    }

    private static List<String> layMang(ResultSet rs, String cot) throws SQLException {
        Array mang = rs.getArray(cot);
        return mang == null ? List.of() : List.of((String[]) mang.getArray());
    }

    private static ApiException khongTimThay() {
        return ApiException.tao(HttpStatus.NOT_FOUND, "MSG-E010", "tài khoản");
    }
}
