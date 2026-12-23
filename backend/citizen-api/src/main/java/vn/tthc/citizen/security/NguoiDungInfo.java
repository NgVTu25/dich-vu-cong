/* Thông tin người dùng trả về cho client (không chứa mật khẩu). */
package vn.tthc.citizen.security;

import java.util.UUID;
import vn.tthc.citizen.domain.NguoiDung;

public record NguoiDungInfo(UUID id, String username, String fullName, String role, String citizenId,
                            String email, String phone, String agency, Integer provinceCode,
                            String provinceName, Integer wardCode, String wardName, String addressDetail) {
    public static NguoiDungInfo tuNguoiDung(NguoiDung u) {
        return new NguoiDungInfo(u.getMaNguoiDung(), u.getTenDangNhap(), u.getHoTen(), u.getVaiTro().name(), u.getSoCanCuocCongDan(),
                u.getEmail(), u.getSoDienThoai(), u.getDonVi(), u.getMaTinh(), u.getTenTinh(),
                u.getMaXa(), u.getTenXa(), u.getDiaChiChiTiet());
    }
}
