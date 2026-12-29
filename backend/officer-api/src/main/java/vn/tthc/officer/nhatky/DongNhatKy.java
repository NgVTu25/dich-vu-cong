package vn.tthc.officer.nhatky;

import java.time.Instant;
import java.util.UUID;

/** Một dòng NHAT_KY_THAO_TAC (TBL-016). Chỉ chứa ID và mã, không chứa dữ liệu cá nhân. */
public record DongNhatKy(UUID id, Instant thoiDiem, ThaoTac thaoTac, UUID idNguoiThucHien, String loaiDoiTuong,
                         UUID idDoiTuong, String chiTiet) {

    public static DongNhatKy veTaiKhoan(ThaoTac thaoTac, UUID idNguoiThucHien, UUID idTaiKhoan, String chiTiet) {
        return taoDong(thaoTac, idNguoiThucHien, "ACCOUNT", idTaiKhoan, chiTiet);
    }

    public static DongNhatKy veHoSo(ThaoTac thaoTac, UUID idNguoiThucHien, UUID idHoSo, String chiTiet) {
        return taoDong(thaoTac, idNguoiThucHien, "APPLICATION", idHoSo, chiTiet);
    }

    public static DongNhatKy veBieuMau(ThaoTac thaoTac, UUID idNguoiThucHien, UUID idPhienBan, String chiTiet) {
        return taoDong(thaoTac, idNguoiThucHien, "FORM", idPhienBan, chiTiet);
    }

    private static DongNhatKy taoDong(ThaoTac thaoTac, UUID idNguoiThucHien, String loai, UUID idDoiTuong, String chiTiet) {
        return new DongNhatKy(UUID.randomUUID(), Instant.now(), thaoTac, idNguoiThucHien,
                idDoiTuong == null ? null : loai, idDoiTuong, chiTiet);
    }
}
