/* Đối chiếu thông tin tài khoản khai với dữ liệu dân cư (F-OFF-014). */
package vn.tthc.officer.taikhoan;

import vn.tthc.officer.doichieu.GiaTriDanCu;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import vn.tthc.officer.doichieu.DoiChieuDtos.MucDoiChieu;
import vn.tthc.officer.taikhoan.TaiKhoanCongDanDtos.DuLieuDanCu;
import vn.tthc.officer.taikhoan.TaiKhoanCongDanDtos.TaiKhoan;

final class DoiChieuTaiKhoan {

    private static final String DOI_TUONG = "TAI_KHOAN";

    private DoiChieuTaiKhoan() {
    }

    static List<MucDoiChieu> taoDanhSach(TaiKhoan taiKhoan, Map<String, Object> banGhiDanCu) {
        return List.of(
                taoMucDoiChieu("hoTen", "Họ và tên", "TEXT", taiKhoan.hoTen(), null, banGhiDanCu, "ho_ten", null),
                taoMucDoiChieu("soDienThoai", "Số điện thoại", "CODE", taiKhoan.soDienThoai(), null, banGhiDanCu, "so_dien_thoai", null),
                taoMucDoiChieu("email", "Email", "TEXT", taiKhoan.email(), null, banGhiDanCu, "email", null),
                taoMucDoiChieu("maTinh", "Tỉnh/Thành phố", "CODE", chuyenThanhChuoi(taiKhoan.maTinh()),
                        ghepMaVaTen(taiKhoan.maTinh(), taiKhoan.tenTinh()), banGhiDanCu, "ma_tinh_hien_tai",
                        banGhiDanCu == null ? null : ghepMaVaTen(banGhiDanCu.get("ma_tinh_hien_tai"), (String) banGhiDanCu.get("ten_tinh_hien_tai"))),
                taoMucDoiChieu("maXa", "Phường/Xã", "CODE", chuyenThanhChuoi(taiKhoan.maXa()),
                        ghepMaVaTen(taiKhoan.maXa(), taiKhoan.tenXa()), banGhiDanCu, "ma_xa_hien_tai",
                        banGhiDanCu == null ? null : ghepMaVaTen(banGhiDanCu.get("ma_xa_hien_tai"), (String) banGhiDanCu.get("ten_xa_hien_tai"))),
                taoMucDoiChieu("diaChiChiTiet", "Địa chỉ chi tiết", "ADDRESS_TEXT", taiKhoan.diaChiChiTiet(), null, banGhiDanCu,
                        "dia_chi_hien_tai", null));
    }

    private static MucDoiChieu taoMucDoiChieu(String khoa, String nhan, String kieu, String giaTriKhaiTho, String giaTriKhaiHienThi,
                             Map<String, Object> banGhiDanCu, String cotDanCu, String giaTriDanCuHienThi) {
        if (GiaTriDanCu.laRong(giaTriKhaiTho)) {
            return new MucDoiChieu(DOI_TUONG, khoa, nhan, kieu, null, null, "EMPTY");
        }
        String giaTriKhai = giaTriKhaiHienThi != null ? giaTriKhaiHienThi : giaTriKhaiTho.trim();
        if (banGhiDanCu == null) {
            return new MucDoiChieu(DOI_TUONG, khoa, nhan, kieu, giaTriKhai, null, "NOT_FOUND");
        }
        String giaTriDanCuTho = chuyenThanhChuoi(banGhiDanCu.get(cotDanCu));
        String giaTriDanCu = giaTriDanCuHienThi != null ? giaTriDanCuHienThi : (GiaTriDanCu.laRong(giaTriDanCuTho) ? "—" : giaTriDanCuTho);
        String ketQua = GiaTriDanCu.giongNhau(kieu, giaTriKhaiTho, giaTriDanCuTho) ? "MATCH" : "MISMATCH";
        return new MucDoiChieu(DOI_TUONG, khoa, nhan, kieu, giaTriKhai, giaTriDanCu, ketQua);
    }

    static DuLieuDanCu taoThongTinDanCu(Map<String, Object> banGhi) {
        java.sql.Date ngaySinh = (java.sql.Date) banGhi.get("ngay_sinh");
        return new DuLieuDanCu(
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
}
