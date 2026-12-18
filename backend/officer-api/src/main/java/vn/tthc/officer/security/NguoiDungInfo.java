/* Thông tin người dùng trả về cho frontend (không bao giờ chứa mật khẩu). */
package vn.tthc.officer.security;

import java.util.UUID;
import vn.tthc.officer.domain.NguoiDung;

public record NguoiDungInfo(UUID id, String username, String fullName, String role,
                            String citizenId, String email, String phone, String agency) {

    public static NguoiDungInfo of(NguoiDung u) {
        return new NguoiDungInfo(u.id(), u.username(), u.fullName(), u.role().name(),
                u.citizenId(), u.email(), u.phone(), u.agency());
    }
}
