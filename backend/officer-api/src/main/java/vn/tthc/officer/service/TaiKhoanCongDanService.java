/** Nghiệp vụ duyệt tài khoản người dân (F-OFF-014): API-OFF-005, 006, 007, 011. */
package vn.tthc.officer.service;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.tthc.officer.domain.NguoiDungStatus;
import vn.tthc.officer.security.CurrentUser;
import vn.tthc.officer.web.ApiException;
import vn.tthc.officer.web.DoiChieuDtos.Item;
import vn.tthc.officer.web.DoiChieuDtos.Summary;
import vn.tthc.officer.web.PageResult;
import vn.tthc.officer.web.TaiKhoanCongDanDtos.Account;
import vn.tthc.officer.web.TaiKhoanCongDanDtos.AccountDetail;
import vn.tthc.officer.web.TaiKhoanCongDanDtos.AccountRow;
import vn.tthc.officer.web.TaiKhoanCongDanDtos.AutoRejectAccountsResponse;
import vn.tthc.officer.web.TaiKhoanCongDanDtos.Registry;

@Service
public class TaiKhoanCongDanService {

    private static final Logger log = LoggerFactory.getLogger(TaiKhoanCongDanService.class);
    private static final String DOI_TUONG = "TAI_KHOAN";

    private final NamedParameterJdbcTemplate jdbc;
    private final KiemTraThongTinCoBan kiemTraThongTinCoBan;

    public TaiKhoanCongDanService(NamedParameterJdbcTemplate jdbc, KiemTraThongTinCoBan kiemTraThongTinCoBan) {
        this.jdbc = jdbc;
        this.kiemTraThongTinCoBan = kiemTraThongTinCoBan;
    }

    @Transactional(readOnly = true, timeout = 5)
    public PageResult<AccountRow> layDanhSach(NguoiDungStatus trangThai, int trang, int kichThuoc) {
        Map<String, Object> thamSo = Map.of("trangThai", trangThai.name(), "kichThuoc", kichThuoc,
                "viTriBatDau", (long) trang * kichThuoc);
        List<AccountRow> danhSach = jdbc.query("""
                SELECT u.ID, u.HO_TEN, u.SO_CCCD, u.SO_DIEN_THOAI, u.EMAIL, u.NGAY_TAO, u.TRANG_THAI,
                       (r.SO_CCCD IS NOT NULL) AS co_du_lieu_dan_cu
                  FROM NGUOI_DUNG u
                  LEFT JOIN CONG_DAN r ON r.SO_CCCD = u.SO_CCCD
                 WHERE u.VAI_TRO = 'CITIZEN' AND u.TRANG_THAI = :trangThai
                 ORDER BY u.NGAY_TAO ASC, u.ID
                 LIMIT :kichThuoc OFFSET :viTriBatDau""", thamSo, (rs, i) -> new AccountRow(
                layUuid(rs, "id"), rs.getString("ho_ten"), rs.getString("so_cccd"), rs.getString("so_dien_thoai"),
                rs.getString("email"), layThoiDiem(rs, "ngay_tao"), rs.getString("trang_thai"),
                rs.getBoolean("co_du_lieu_dan_cu")));
        Long tongSo = jdbc.queryForObject(
                "SELECT count(*) FROM NGUOI_DUNG WHERE VAI_TRO = 'CITIZEN' AND TRANG_THAI = :trangThai",
                thamSo, Long.class);
        return PageResult.tao(danhSach, trang, kichThuoc, tongSo == null ? 0 : tongSo);
    }

    @Transactional(readOnly = true, timeout = 5)
    public AccountDetail layChiTiet(UUID id) {
        List<Account> danhSach = jdbc.query("""
                SELECT u.*, rv.HO_TEN AS TEN_NGUOI_DUYET
                  FROM NGUOI_DUNG u
                  LEFT JOIN NGUOI_DUNG rv ON rv.ID = u.ID_NGUOI_DUYET
                 WHERE u.ID = :id AND u.VAI_TRO = 'CITIZEN'""", Map.of("id", id), (rs, i) -> new Account(
                layUuid(rs, "id"), rs.getString("ho_ten"), rs.getString("so_cccd"), rs.getString("so_dien_thoai"),
                rs.getString("email"), laySoNguyen(rs, "ma_tinh"), rs.getString("ten_tinh"),
                laySoNguyen(rs, "ma_xa"), rs.getString("ten_xa"), rs.getString("dia_chi_chi_tiet"),
                layThoiDiem(rs, "ngay_tao"), rs.getString("trang_thai"), rs.getString("ten_nguoi_duyet"),
                layThoiDiem(rs, "ngay_duyet"), rs.getString("ghi_chu_duyet")));
        if (danhSach.isEmpty()) {
            throw ApiException.tao(HttpStatus.NOT_FOUND, "MSG-E010", "tài khoản");
        }
        Account taiKhoan = danhSach.get(0);
        Map<String, Object> banGhiDanCu = null;
        if (taiKhoan.citizenId() != null) {
            List<Map<String, Object>> danhSachDanCu = jdbc.queryForList("""
                    SELECT r.*,
                           h.SO_CCCD_CHU_HO,
                           ch.HO_TEN AS HO_TEN_CHU_HO,
                           CASE WHEN h.ID IS NOT NULL THEN tv.QUAN_HE_VOI_CHU_HO END AS QUAN_HE_VOI_CHU_HO
                      FROM CONG_DAN r
                      LEFT JOIN THANH_VIEN_HO tv
                        ON tv.SO_CCCD = r.SO_CCCD AND tv.DANG_CU_TRU = TRUE
                      LEFT JOIN HO_GIA_DINH h
                        ON h.ID = tv.ID_HO_GIA_DINH AND h.LOAI_HO = 'THUONG_TRU' AND h.TRANG_THAI = 'ACTIVE'
                      LEFT JOIN CONG_DAN ch
                        ON ch.SO_CCCD = h.SO_CCCD_CHU_HO
                     WHERE r.SO_CCCD = :soCccd
                     ORDER BY CASE WHEN h.ID IS NOT NULL THEN 0 ELSE 1 END, tv.NGAY_VAO_HO DESC
                     LIMIT 1""", Map.of("soCccd", taiKhoan.citizenId()));
            if (!danhSachDanCu.isEmpty()) {
                banGhiDanCu = danhSachDanCu.get(0);
            }
        }
        List<Item> mucDoiChieu = taoDanhSachDoiChieu(taiKhoan, banGhiDanCu);
        var ketQuaCoBan = kiemTraThongTinCoBan.kiemTraTaiKhoan(
                taiKhoan.citizenId(), taiKhoan.fullName(), taiKhoan.phone(),
                banGhiDanCu == null ? null : (String) banGhiDanCu.get("so_cccd"),
                banGhiDanCu == null ? null : (String) banGhiDanCu.get("ho_ten"),
                banGhiDanCu == null ? null : (String) banGhiDanCu.get("so_dien_thoai"));
        return new AccountDetail(taiKhoan, banGhiDanCu == null ? null : taoThongTinDanCu(banGhiDanCu), Summary.tao(mucDoiChieu), mucDoiChieu,
                ketQuaCoBan.khop(), ketQuaCoBan.truongLech());
    }

    @Transactional(timeout = 5)
    public AccountDetail xetDuyet(UUID id, String quyetDinh, String ghiChu) {
        AccountDetail chiTiet = layChiTiet(id);
        if (!NguoiDungStatus.PENDING.name().equals(chiTiet.account().status())) {
            throw ApiException.tao(HttpStatus.CONFLICT, "MSG-E019");
        }
        boolean pheDuyet = "APPROVE".equals(quyetDinh);
        if (pheDuyet && !chiTiet.basicInfoMatched()) {
            throw ApiException.tao(HttpStatus.BAD_REQUEST, "MSG-E021", String.join(", ", chiTiet.basicInfoMismatches()));
        }
        UUID nguoiDuyet = CurrentUser.layMaNguoiDung();
        Map<String, Object> thamSo = new HashMap<>();
        thamSo.put("trangThaiMoi", (pheDuyet ? NguoiDungStatus.ACTIVE : NguoiDungStatus.REJECTED).name());
        thamSo.put("maNguoiDuyet", nguoiDuyet);
        thamSo.put("thoiDiem", Timestamp.from(Instant.now()));
        thamSo.put("ghiChu", ghiChu == null || ghiChu.isBlank() ? null : ghiChu.trim());
        thamSo.put("id", id);
        // Điều kiện PENDING chặn hai cán bộ xử lý cùng lúc.
        int soDongCapNhat = jdbc.update("""
                UPDATE NGUOI_DUNG
                   SET TRANG_THAI = :trangThaiMoi, ID_NGUOI_DUYET = :maNguoiDuyet, NGAY_DUYET = :thoiDiem, GHI_CHU_DUYET = :ghiChu,
                       NGAY_SUA = :thoiDiem, NGUOI_SUA = :maNguoiDuyet
                 WHERE ID = :id AND VAI_TRO = 'CITIZEN' AND TRANG_THAI = 'PENDING'""", thamSo);
        if (soDongCapNhat == 0) {
            throw ApiException.tao(HttpStatus.CONFLICT, "MSG-E019");
        }
        log.info("account.reviewed id={} decision={} by={}", id, quyetDinh, nguoiDuyet);
        return layChiTiet(id);
    }

    @Transactional(timeout = 10)
    public AutoRejectAccountsResponse tuDongTuChoiKhongKhop() {
        // Khóa dòng để không ghi đè quyết định của cán bộ khác đang duyệt.
        List<Map<String, Object>> danhSachChoDuyet = jdbc.queryForList("""
                SELECT u.ID, u.SO_CCCD, u.HO_TEN, u.SO_DIEN_THOAI,
                       r.SO_CCCD AS CCCD_DAN_CU, r.HO_TEN AS HO_TEN_DAN_CU, r.SO_DIEN_THOAI AS SDT_DAN_CU
                  FROM NGUOI_DUNG u
                  LEFT JOIN CONG_DAN r ON r.SO_CCCD = u.SO_CCCD
                 WHERE u.VAI_TRO = 'CITIZEN'
                   AND u.TRANG_THAI = 'PENDING'
                 ORDER BY u.NGAY_TAO ASC, u.ID ASC
                   FOR UPDATE OF u""", Map.of());

        UUID maCanBo = CurrentUser.layMaNguoiDung();
        Timestamp thoiDiem = Timestamp.from(Instant.now());
        List<String> cccdBiTuChoi = new ArrayList<>();
        List<SqlParameterSource> danhSachCapNhat = new ArrayList<>();
        for (Map<String, Object> dong : danhSachChoDuyet) {
            String soCccd = (String) dong.get("so_cccd");
            var ketQua = kiemTraThongTinCoBan.kiemTraTaiKhoan(
                    soCccd, (String) dong.get("ho_ten"), (String) dong.get("so_dien_thoai"),
                    (String) dong.get("cccd_dan_cu"), (String) dong.get("ho_ten_dan_cu"), (String) dong.get("sdt_dan_cu"));
            if (ketQua.khop()) {
                continue;
            }
            UUID maTaiKhoan = (UUID) dong.get("id");
            cccdBiTuChoi.add(soCccd != null ? soCccd : maTaiKhoan.toString());
            danhSachCapNhat.add(new MapSqlParameterSource(Map.of("maCanBo", maCanBo, "thoiDiem", thoiDiem, "id", maTaiKhoan, "lyDo",
                    "Tự động từ chối do không khớp thông tin cơ bản: " + String.join(", ", ketQua.truongLech()))));
        }
        jdbc.batchUpdate("""
                UPDATE NGUOI_DUNG
                   SET TRANG_THAI = 'REJECTED', ID_NGUOI_DUYET = :maCanBo, NGAY_DUYET = :thoiDiem, GHI_CHU_DUYET = :lyDo,
                       NGAY_SUA = :thoiDiem, NGUOI_SUA = :maCanBo
                 WHERE ID = :id""",
                danhSachCapNhat.toArray(SqlParameterSource[]::new));

        log.info("account.auto_reject checked={} rejected={} by={}",
                danhSachChoDuyet.size(), cccdBiTuChoi.size(), maCanBo);
        return new AutoRejectAccountsResponse(
                danhSachChoDuyet.size(), cccdBiTuChoi.size(), cccdBiTuChoi);
    }

    private static List<Item> taoDanhSachDoiChieu(Account taiKhoan, Map<String, Object> banGhiDanCu) {
        return List.of(
                taoMucDoiChieu("fullName", "Họ và tên", "TEXT", taiKhoan.fullName(), null, banGhiDanCu, "ho_ten", null),
                taoMucDoiChieu("phone", "Số điện thoại", "CODE", taiKhoan.phone(), null, banGhiDanCu, "so_dien_thoai", null),
                taoMucDoiChieu("email", "Email", "TEXT", taiKhoan.email(), null, banGhiDanCu, "email", null),
                taoMucDoiChieu("provinceCode", "Tỉnh/Thành phố", "CODE", chuyenThanhChuoi(taiKhoan.provinceCode()),
                        ghepMaVaTen(taiKhoan.provinceCode(), taiKhoan.provinceName()), banGhiDanCu, "ma_tinh_hien_tai",
                        banGhiDanCu == null ? null : ghepMaVaTen(banGhiDanCu.get("ma_tinh_hien_tai"), (String) banGhiDanCu.get("ten_tinh_hien_tai"))),
                taoMucDoiChieu("wardCode", "Phường/Xã", "CODE", chuyenThanhChuoi(taiKhoan.wardCode()),
                        ghepMaVaTen(taiKhoan.wardCode(), taiKhoan.wardName()), banGhiDanCu, "ma_xa_hien_tai",
                        banGhiDanCu == null ? null : ghepMaVaTen(banGhiDanCu.get("ma_xa_hien_tai"), (String) banGhiDanCu.get("ten_xa_hien_tai"))),
                taoMucDoiChieu("addressDetail", "Địa chỉ chi tiết", "ADDRESS_TEXT", taiKhoan.addressDetail(), null, banGhiDanCu,
                        "dia_chi_hien_tai", null));
    }

    private static Item taoMucDoiChieu(String ma, String nhan, String kieu, String giaTriKhaiTho, String giaTriKhaiHienThi,
                             Map<String, Object> banGhiDanCu, String cotDanCu, String giaTriDanCuHienThi) {
        if (GiaTriDanCu.laRong(giaTriKhaiTho)) {
            return new Item(DOI_TUONG, ma, nhan, kieu, null, null, "EMPTY");
        }
        String giaTriKhai = giaTriKhaiHienThi != null ? giaTriKhaiHienThi : giaTriKhaiTho.trim();
        if (banGhiDanCu == null) {
            return new Item(DOI_TUONG, ma, nhan, kieu, giaTriKhai, null, "NOT_FOUND");
        }
        String giaTriDanCuTho = chuyenThanhChuoi(banGhiDanCu.get(cotDanCu));
        String giaTriDanCu = giaTriDanCuHienThi != null ? giaTriDanCuHienThi : (GiaTriDanCu.laRong(giaTriDanCuTho) ? "—" : giaTriDanCuTho);
        String ketQua = GiaTriDanCu.giongNhau(kieu, giaTriKhaiTho, giaTriDanCuTho) ? "MATCH" : "MISMATCH";
        return new Item(DOI_TUONG, ma, nhan, kieu, giaTriKhai, giaTriDanCu, ketQua);
    }

    private static Registry taoThongTinDanCu(Map<String, Object> banGhi) {
        java.sql.Date ngaySinh = (java.sql.Date) banGhi.get("ngay_sinh");
        return new Registry(
                (String) banGhi.get("so_cccd"), (String) banGhi.get("ho_ten"),
                ngaySinh == null ? null : ngaySinh.toLocalDate(), (String) banGhi.get("gioi_tinh"), (String) banGhi.get("quoc_tich"),
                (String) banGhi.get("dan_toc"), (String) banGhi.get("que_quan"),
                ghepDiaChi(banGhi, "dia_chi_thuong_tru", "ten_xa_thuong_tru", "ten_tinh_thuong_tru"),
                ghepDiaChi(banGhi, "dia_chi_hien_tai", "ten_xa_hien_tai", "ten_tinh_hien_tai"),
                (String) banGhi.get("so_cccd_chu_ho"), (String) banGhi.get("ho_ten_chu_ho"),
                (String) banGhi.get("quan_he_voi_chu_ho"));
    }

    private static String ghepDiaChi(Map<String, Object> banGhi, String cotChiTiet, String cotXa, String cotTinh) {
        List<String> cacPhan = new ArrayList<>(3);
        for (String cot : List.of(cotChiTiet, cotXa, cotTinh)) {
            String giaTri = (String) banGhi.get(cot);
            if (giaTri != null && !giaTri.isBlank()) {
                cacPhan.add(giaTri.trim());
            }
        }
        return cacPhan.isEmpty() ? null : String.join(", ", cacPhan);
    }

    private static String ghepMaVaTen(Object ma, String ten) {
        if (ma == null) return "—";
        return ten == null || ten.isBlank() ? ma.toString() : ma + " – " + ten;
    }

    private static String chuyenThanhChuoi(Object giaTri) {
        return giaTri == null ? null : giaTri.toString();
    }

    private static Instant layThoiDiem(ResultSet rs, String tenCot) throws SQLException {
        Timestamp thoiDiem = rs.getTimestamp(tenCot);
        return thoiDiem == null ? null : thoiDiem.toInstant();
    }

    private static UUID layUuid(ResultSet rs, String tenCot) throws SQLException {
        return rs.getObject(tenCot, UUID.class);
    }

    private static Integer laySoNguyen(ResultSet rs, String tenCot) throws SQLException {
        int giaTri = rs.getInt(tenCot);
        return rs.wasNull() ? null : giaTri;
    }
}
