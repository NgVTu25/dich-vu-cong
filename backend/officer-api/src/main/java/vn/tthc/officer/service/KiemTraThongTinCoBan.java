/** Kiểm tra khớp thông tin cơ bản (CCCD, họ tên, SĐT) của tài khoản với bảng CONG_DAN. */
package vn.tthc.officer.service;

import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class KiemTraThongTinCoBan {

    public record KetQuaKiemTraCoBan(boolean matched, List<String> mismatches) {}

    public KetQuaKiemTraCoBan kiemTraTaiKhoan(String citizenId, String fullName, String phone,
                                              String registryCitizenId, String registryFullName,
                                              String registryPhone) {
        if (GiaTriDanCu.isEmpty(citizenId)) {
            return new KetQuaKiemTraCoBan(false, List.of("Số CCCD (chưa nhập)"));
        }
        if (registryCitizenId == null) {
            return new KetQuaKiemTraCoBan(false, List.of("Số CCCD (không tồn tại trong dữ liệu dân cư)"));
        }
        List<String> mismatches = new ArrayList<>();
        if (!GiaTriDanCu.same("TEXT", fullName, registryFullName)) {
            mismatches.add("Họ và tên");
        }
        if (!GiaTriDanCu.same("CODE", phone, registryPhone)) {
            mismatches.add("Số điện thoại");
        }
        return new KetQuaKiemTraCoBan(mismatches.isEmpty(), mismatches);
    }
}
