/** DTO duyệt tài khoản người dân (API-OFF-005). */
package vn.tthc.officer.web;

import java.time.Instant;
import java.util.UUID;

public final class TaiKhoanCongDanDtos {

    private TaiKhoanCongDanDtos() {}

    public record AccountRow(UUID id, String fullName, String citizenId, String phone, String email, Instant createdAt,
                             String status, boolean inRegistry) {}
}
