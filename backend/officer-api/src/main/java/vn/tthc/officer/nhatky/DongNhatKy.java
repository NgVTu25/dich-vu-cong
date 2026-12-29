package vn.tthc.officer.nhatky;

import java.time.Instant;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;

/** Một dòng NHAT_KY_THAO_TAC (TBL-016). Ngoài IP, chỉ chứa ID và mã, không chứa dữ liệu cá nhân. */
public record DongNhatKy(UUID id, Instant thoiDiem, ThaoTac thaoTac, UUID idNguoiThucHien, String loaiDoiTuong,
                         UUID idDoiTuong, String chiTiet, String diaChiIp) {

    /** Thuộc tính request do KhoaNoiBoFilter đặt. */
    public static final String THUOC_TINH_IP = "diaChiIp";
    // Chỉ nhận dạng IPv4, IPv6: giá trị khác (dài quá cột, số CCCD giả làm IP) thì bỏ.
    private static final Pattern DANG_IP = Pattern.compile("(?=.*[.:])[0-9a-fA-F.:]{2,45}");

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
                idDoiTuong == null ? null : loai, idDoiTuong, chiTiet, layDiaChiIp());
    }

    /** Đọc ngay trên luồng của request; ngoài request (job) thì null. */
    private static String layDiaChiIp() {
        var yeuCau = RequestContextHolder.getRequestAttributes();
        if (yeuCau == null) return null;
        Object ip = yeuCau.getAttribute(THUOC_TINH_IP, RequestAttributes.SCOPE_REQUEST);
        return ip instanceof String s && DANG_IP.matcher(s).matches() ? s : null;
    }
}
