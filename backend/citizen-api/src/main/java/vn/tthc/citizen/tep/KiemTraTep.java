/* Kiểm tra một tệp đính kèm theo thành phần hồ sơ: dung lượng, đuôi tệp và byte đầu tệp (F-CIT-005). */
package vn.tthc.citizen.tep;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.web.multipart.MultipartFile;
import vn.tthc.citizen.common.ApiException;
import vn.tthc.citizen.thutuc.GiayToYeuCau;

public final class KiemTraTep {

    private static final List<String> DUOI_TEP_MAC_DINH = List.of("pdf", "jpg", "jpeg", "png");
    private static final long DUNG_LUONG_TOI_DA_MAC_DINH = 10L * 1024 * 1024;
    private static final int DO_DAI_TEN_TOI_DA = 255;

    private KiemTraTep() {
    }

    /** Tệp đã qua kiểm tra; loại tệp và đuôi lấy theo nội dung, không theo Content-Type của trình duyệt. */
    public record TepDaKiemTra(String tenTep, String loaiTep, String duoiTep, byte[] noiDung) {}

    enum DinhDangTep {
        PDF("application/pdf", new int[] {0x25, 0x50, 0x44, 0x46, 0x2D}, "pdf"),
        JPEG("image/jpeg", new int[] {0xFF, 0xD8, 0xFF}, "jpg", "jpeg"),
        PNG("image/png", new int[] {0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A}, "png");

        final String loaiTep;
        final int[] byteDau;
        final List<String> duoiTep;

        DinhDangTep(String loaiTep, int[] byteDau, String... duoiTep) {
            this.loaiTep = loaiTep;
            this.byteDau = byteDau;
            this.duoiTep = List.of(duoiTep);
        }

        /** Trả null khi nội dung không phải PDF, JPEG hay PNG. */
        static DinhDangTep nhanDien(byte[] noiDung) {
            return Arrays.stream(values()).filter(d -> d.khopByteDau(noiDung)).findFirst().orElse(null);
        }

        private boolean khopByteDau(byte[] noiDung) {
            if (noiDung.length < byteDau.length) return false;
            for (int i = 0; i < byteDau.length; i++) {
                if ((noiDung[i] & 0xFF) != byteDau[i]) return false;
            }
            return true;
        }
    }

    /** Xét dung lượng trước, rồi mới đọc nội dung vào bộ nhớ. */
    public static TepDaKiemTra kiemTra(GiayToYeuCau giayTo, MultipartFile tepGui) throws IOException {
        if (tepGui == null || tepGui.isEmpty()) throw loi("MSG-E008", "tệp");
        boolean coGioiHanRieng = giayTo.dungLuongToiDaKb() != null;
        long dungLuongToiDa = coGioiHanRieng ? giayTo.dungLuongToiDaKb() * 1024L : DUNG_LUONG_TOI_DA_MAC_DINH;
        if (tepGui.getSize() > dungLuongToiDa) {
            throw loi("MSG-E013", coGioiHanRieng ? dungLuongToiDa / 1024 + " KB" : "10 MB");
        }
        byte[] noiDung = tepGui.getBytes();
        String tenGoc = tepGui.getOriginalFilename();

        DinhDangTep dinhDang = DinhDangTep.nhanDien(noiDung);
        String tenTep = chuanHoaTen(tenGoc);
        if (tenTep.isEmpty() && dinhDang != null) tenTep = "tep." + dinhDang.duoiTep.getFirst();
        List<String> duoiChoPhep = giayTo.loaiTep() != null ? giayTo.loaiTep() : DUOI_TEP_MAC_DINH;
        String duoiTep = tenTep.substring(tenTep.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
        if (dinhDang == null || !duoiChoPhep.contains(duoiTep) || !dinhDang.duoiTep.contains(duoiTep)) {
            throw loi("MSG-E012", String.join(", ", duoiChoPhep).toUpperCase(Locale.ROOT));
        }
        return new TepDaKiemTra(tenTep, dinhDang.loaiTep, dinhDang.duoiTep.getFirst(), noiDung);
    }

    private static ApiException loi(String code, Object... args) {
        return ApiException.tao(HttpStatus.BAD_REQUEST, code, args);
    }

    /** Bỏ đường dẫn, cắt còn 255 ký tự nhưng giữ đuôi tệp. */
    private static String chuanHoaTen(String tenGoc) {
        if (tenGoc == null) return "";
        String ten = tenGoc.substring(Math.max(tenGoc.lastIndexOf('/'), tenGoc.lastIndexOf('\\')) + 1).trim();
        if (ten.length() <= DO_DAI_TEN_TOI_DA) return ten;
        int viTriCham = ten.lastIndexOf('.');
        String duoi = viTriCham >= 0 && ten.length() - viTriCham <= 10 ? ten.substring(viTriCham) : "";
        return ten.substring(0, DO_DAI_TEN_TOI_DA - duoi.length()) + duoi;
    }
}
