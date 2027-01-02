/* Dữ liệu vào/ra của API hồ sơ. Tên thuộc tính cũng là tên trường JSON. */
package vn.tthc.citizen.hoso;

import com.fasterxml.jackson.annotation.JsonRawValue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import tools.jackson.databind.JsonNode;
import vn.tthc.citizen.tep.TepHoSo;
import vn.tthc.citizen.thutuc.ThuTuc;

public final class HoSoDtos {

    private HoSoDtos() {
    }

    public record YeuCauTaoHoSo(String maThuTuc, JsonNode duLieuToKhai, Integer phienBanBieuMau) {}

    public record YeuCauSuaHoSo(JsonNode duLieuToKhai) {}

    public record YeuCauNopBoSung(String ghiChu, JsonNode duLieuToKhai, List<UUID> xoaTep) {}

    /** Tham số của API danh sách. Là lớp có setter, không phải record, để Spring báo đủ lỗi của mọi tham số một lần. */
    public static class YeuCauLietKe {

        private static final String KY_TU_CUA_MA = "[\\w-]*";

        private TrangThaiHoSo trangThai;
        @Pattern(regexp = KY_TU_CUA_MA) private String maThuTuc;
        @Pattern(regexp = KY_TU_CUA_MA) private String maHoSo;
        @Min(0) @Max(1_000_000) private int trang = 0;
        @Min(1) @Max(100) private int kichThuoc = 20;

        public TrangThaiHoSo getTrangThai() { return trangThai; }
        public String getMaThuTuc() { return maThuTuc; }
        public String getMaHoSo() { return maHoSo; }
        public int getTrang() { return trang; }
        public int getKichThuoc() { return kichThuoc; }

        public void setTrangThai(TrangThaiHoSo trangThai) { this.trangThai = trangThai; }
        public void setMaThuTuc(String maThuTuc) { this.maThuTuc = maThuTuc; }
        public void setMaHoSo(String maHoSo) { this.maHoSo = maHoSo; }
        public void setTrang(Integer trang) { if (trang != null) this.trang = trang; }
        public void setKichThuoc(Integer kichThuoc) { if (kichThuoc != null) this.kichThuoc = kichThuoc; }
    }

    public record KetQuaTrang<T>(List<T> danhSach, int trang, int kichThuoc, long tongSo, int tongSoTrang) {

        public static <T> KetQuaTrang<T> tao(Page<T> page) {
            return new KetQuaTrang<>(page.getContent(), page.getNumber(), page.getSize(), page.getTotalElements(),
                    page.getTotalPages());
        }
    }

    public record HoSoTomTat(UUID id, String maHoSo, String maThuTuc, String tenThuTuc, TrangThaiHoSo trangThai,
                             Instant ngayNop, LocalDate hanGiaiQuyet, Instant ngayTao, Instant ngaySua, boolean choLuuNhap) {}

    public record ThongTinTep(UUID id, String maGiayTo, String tenTep, String loaiTep, long dungLuong, Instant ngayTai) {

        public static ThongTinTep tao(TepHoSo tep) {
            return new ThongTinTep(tep.getId(), tep.getMaGiayTo(), tep.getTenTep(), tep.getLoaiTep(),
                    tep.getDungLuong(), tep.getNgayTai());
        }
    }

    public record SuKienHoSo(String thaoTac, TrangThaiHoSo trangThaiTruoc, TrangThaiHoSo trangThaiSau,
                             String tenNguoiThucHien, String ghiChu, Instant ngayTao) {}

    public record HoSoChiTiet(UUID id, String maHoSo, TrangThaiHoSo trangThai, String maThuTuc, String tenThuTuc,
                              int soNgayXuLy, int phienBanBieuMau, @JsonRawValue String bieuMau,
                              @JsonRawValue String giayToYeuCau, @JsonRawValue String duLieuToKhai,
                              Instant ngayNop, LocalDate hanGiaiQuyet, Instant ngayTao, Instant ngaySua,
                              List<ThongTinTep> tepDinhKem, List<SuKienHoSo> lichSu, boolean choLuuNhap) {

        public static HoSoChiTiet tao(HoSo hoSo, String bieuMau, List<ThongTinTep> tepDinhKem, List<SuKienHoSo> lichSu) {
            ThuTuc thuTuc = hoSo.getThuTuc();
            return new HoSoChiTiet(hoSo.getId(), hoSo.getMaHoSo(), hoSo.getTrangThai(), thuTuc.getMaThuTuc(),
                    thuTuc.getTenThuTuc(), thuTuc.getSoNgayXuLy(), hoSo.getPhienBanBieuMau(), bieuMau,
                    thuTuc.getGiayToYeuCau(), hoSo.getDuLieuToKhai(), hoSo.getNgayNop(), hoSo.getHanGiaiQuyet(),
                    hoSo.getNgayTao(), hoSo.getNgaySua(), tepDinhKem, lichSu, thuTuc.isChoLuuNhap());
        }
    }
}
