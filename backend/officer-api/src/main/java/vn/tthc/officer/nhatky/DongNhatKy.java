package vn.tthc.officer.nhatky;

import java.net.InetAddress;
import java.net.UnknownHostException;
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
    // Chỉ nhận địa chỉ IPv4, IPv6 đúng: giá trị khác (dài quá cột, số CCCD giả làm IP) thì bỏ.
    private static final String SO_IPV4 = "(25[0-5]|2[0-4]\\d|1?\\d?\\d)";
    private static final Pattern IPV4 = Pattern.compile("(" + SO_IPV4 + "\\.){3}" + SO_IPV4);
    private static final Pattern KY_TU_IPV6 = Pattern.compile("(?=.*:)[0-9a-fA-F.:]{2,45}");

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
        return ip instanceof String s && laDiaChiIp(s) ? s : null;
    }

    private static boolean laDiaChiIp(String s) {
        if (IPV4.matcher(s).matches()) return true;
        if (!KY_TU_IPV6.matcher(s).matches()) return false;
        try {
            InetAddress.getByName(s); // chuỗi có dấu ":" được đọc như địa chỉ, không tra DNS
            return true;
        } catch (UnknownHostException e) {
            return false;
        }
    }
}
