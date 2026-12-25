/** Kiểm tra khớp thông tin cơ bản (CCCD, họ tên, SĐT) của tài khoản, tờ khai với bảng CONG_DAN. */
package vn.tthc.officer.service;

import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class KiemTraThongTinCoBan {

    public record KetQuaKiemTraCoBan(boolean khop, List<String> truongLech) {}

    public KetQuaKiemTraCoBan kiemTraTaiKhoan(String soCccd, String hoTen, String soDienThoai,
                                              String soCccdDanCu, String hoTenDanCu,
                                              String soDienThoaiDanCu) {
        return kiemTra(soCccd, hoTen, soDienThoai, soCccdDanCu, hoTenDanCu, soDienThoaiDanCu, true);
    }

    /** coSoDienThoai = false: biểu mẫu không có trường số điện thoại nên không so. */
    public KetQuaKiemTraCoBan kiemTra(String soCccd, String hoTen, String soDienThoai,
                                      String soCccdDanCu, String hoTenDanCu, String soDienThoaiDanCu,
                                      boolean coSoDienThoai) {
        if (GiaTriDanCu.laRong(soCccd)) {
            return new KetQuaKiemTraCoBan(false, List.of("Số CCCD (chưa nhập)"));
        }
        if (soCccdDanCu == null) {
            return new KetQuaKiemTraCoBan(false, List.of("Số CCCD (không tồn tại trong dữ liệu dân cư)"));
        }
        List<String> truongLech = new ArrayList<>();
        if (!GiaTriDanCu.giongNhau("TEXT", hoTen, hoTenDanCu)) {
            truongLech.add("Họ và tên");
        }
        if (coSoDienThoai && !GiaTriDanCu.giongNhau("CODE", soDienThoai, soDienThoaiDanCu)) {
            truongLech.add("Số điện thoại");
        }
        return new KetQuaKiemTraCoBan(truongLech.isEmpty(), truongLech);
    }
}
