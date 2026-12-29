package vn.tthc.officer.nhatky;

import java.time.Instant;
import java.util.UUID;

/** DTO của API-OFF-020. */
public final class NhatKyDtos {

    private NhatKyDtos() {}

    public record NhatKy(UUID id, Instant thoiDiem, String thaoTac, String tenNguoiThucHien, String vaiTroNguoiThucHien,
                         String loaiDoiTuong, String tenDoiTuong, String chiTiet) {}
}
