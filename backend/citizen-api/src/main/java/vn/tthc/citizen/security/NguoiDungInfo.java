/* Thông tin người dùng trả về cho frontend (không bao giờ chứa mật khẩu). */
package vn.tthc.citizen.security;

import java.util.UUID;
import vn.tthc.citizen.domain.NguoiDung;

public record NguoiDungInfo(UUID id, String username, String fullName, String role,
                            String citizenId, String email, String phone, String agency,
                            Integer provinceCode, String provinceName, Integer wardCode, String wardName,
                            String addressDetail) {

    public static NguoiDungInfo of(NguoiDung u) {
        return new NguoiDungInfo(u.getId(), u.getUsername(), u.getFullName(), u.getRole().name(),
                u.getCitizenId(), u.getEmail(), u.getPhone(), u.getAgency(),
                u.getProvinceCode(), u.getProvinceName(), u.getWardCode(), u.getWardName(), u.getAddressDetail());
    }
}
