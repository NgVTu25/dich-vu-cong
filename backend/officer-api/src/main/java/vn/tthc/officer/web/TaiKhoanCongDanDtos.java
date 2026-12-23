/** DTO duyệt tài khoản người dân (API-OFF-005, 006, 007, 011). */
package vn.tthc.officer.web;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import vn.tthc.officer.web.DoiChieuDtos.Item;
import vn.tthc.officer.web.DoiChieuDtos.Summary;

public final class TaiKhoanCongDanDtos {

    private TaiKhoanCongDanDtos() {}

    public record AccountRow(UUID id, String fullName, String citizenId, String phone, String email, Instant createdAt,
                             String status, boolean inRegistry) {}

    public record Account(UUID id, String fullName, String citizenId, String phone, String email, Integer provinceCode,
                          String provinceName, Integer wardCode, String wardName, String addressDetail,
                          Instant createdAt, String status, String reviewedByName, Instant reviewedAt,
                          String reviewNote) {}

    public record Registry(String citizenId, String fullName, LocalDate dateOfBirth, String gender, String nationality,
                           String ethnicity, String placeOfOrigin, String permanentAddress, String currentAddress,
                           String householdHeadCitizenId, String householdHeadName, String relationToHead) {}

    public record AccountDetail(Account account, Registry registry, Summary summary, List<Item> items,
                                boolean basicInfoMatched, List<String> basicInfoMismatches) {}

    public record AutoRejectAccountsResponse(int checkedCount, int rejectedCount, List<String> rejectedCitizenIds) {}

    public record ReviewRequest(String decision, String note) {}
}
