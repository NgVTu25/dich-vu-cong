/** Thông tin tài khoản cán bộ trả về cho client (không bao giờ chứa mật khẩu). */
package vn.tthc.officer.security;

import java.util.UUID;
import vn.tthc.officer.domain.NguoiDung;

public record NguoiDungInfo(
        UUID id,
        String username,
        String fullName,
        String role,
        String email,
        String phone,
        String agency
) {
    public static NguoiDungInfo tuNguoiDung(NguoiDung u) {
        return new NguoiDungInfo(
                u.getMaNguoiDung(),
                u.getTenDangNhap(),
                u.getHoTen(),
                u.getVaiTro().name(),
                u.getEmail(),
                u.getSoDienThoai(),
                u.getDonVi()
        );
    }
}
