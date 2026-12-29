/** Thông tin tài khoản cán bộ trả về cho client (không bao giờ chứa mật khẩu). */
package vn.tthc.officer.xacthuc;

import java.util.UUID;
import vn.tthc.officer.taikhoan.NguoiDung;

public record ThongTinNguoiDung(UUID id, String tenDangNhap, String hoTen, String vaiTro, String email, String soDienThoai,
                                String donVi) {
    public static ThongTinNguoiDung tuNguoiDung(NguoiDung u) {
        return new ThongTinNguoiDung(u.getMaNguoiDung(), u.getTenDangNhap(), u.getHoTen(), u.getVaiTro().name(),
                u.getEmail(), u.getSoDienThoai(), u.getDonVi());
    }
}
