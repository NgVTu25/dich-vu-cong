/* Thông tin người dùng trả về cho client (không chứa mật khẩu). */
package vn.tthc.citizen.xacthuc;

import java.util.UUID;
import vn.tthc.citizen.taikhoan.NguoiDung;

public record ThongTinNguoiDung(UUID id, String tenDangNhap, String hoTen, String vaiTro, String soCccd,
                                String email, String soDienThoai, String donVi, Integer maTinh,
                                String tenTinh, Integer maXa, String tenXa, String diaChiChiTiet) {
    public static ThongTinNguoiDung tuNguoiDung(NguoiDung u) {
        return new ThongTinNguoiDung(u.getMaNguoiDung(), u.getTenDangNhap(), u.getHoTen(), u.getVaiTro().name(), u.getSoCanCuocCongDan(),
                u.getEmail(), u.getSoDienThoai(), u.getDonVi(), u.getMaTinh(), u.getTenTinh(),
                u.getMaXa(), u.getTenXa(), u.getDiaChiChiTiet());
    }
}
