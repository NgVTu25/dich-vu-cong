/* TBL-001 – tài khoản người dùng (người dân, cán bộ, quản trị). Mật khẩu chỉ lưu dạng băm BCrypt. */
package vn.tthc.officer.domain;

import java.util.UUID;

public record NguoiDung(UUID id, String username, String passwordHash, String fullName, VaiTro role,
                        String citizenId, String email, String phone, String agency) {}
