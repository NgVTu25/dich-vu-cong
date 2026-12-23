/* Dữ liệu vào/ra của API hồ sơ. Tên thuộc tính cũng là tên trường JSON. */
package vn.tthc.citizen.web;

import com.fasterxml.jackson.annotation.JsonRawValue;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import tools.jackson.databind.JsonNode;
import vn.tthc.citizen.domain.HoSo;
import vn.tthc.citizen.domain.TepHoSo;
import vn.tthc.citizen.domain.ThuTuc;
import vn.tthc.citizen.domain.TrangThaiHoSo;

public final class HoSoDtos {

    private HoSoDtos() {
    }

    public record YeuCauTaoHoSo(String maThuTuc, JsonNode duLieuToKhai) {}

    public record YeuCauSuaHoSo(JsonNode duLieuToKhai) {}

    public record KetQuaTrang<T>(List<T> danhSach, int trang, int kichThuoc, long tongSo, int tongSoTrang) {

        public static <T> KetQuaTrang<T> tao(Page<T> page) {
            return new KetQuaTrang<>(page.getContent(), page.getNumber(), page.getSize(), page.getTotalElements(),
                    page.getTotalPages());
        }
    }

    public record HoSoTomTat(UUID id, String maHoSo, String maThuTuc, String tenThuTuc, TrangThaiHoSo trangThai,
                             Instant ngayNop, LocalDate hanGiaiQuyet, Instant ngayTao, Instant ngaySua) {

        public static HoSoTomTat tao(HoSo hoSo) {
            return new HoSoTomTat(hoSo.getId(), hoSo.getMaHoSo(), hoSo.getThuTuc().getMaThuTuc(),
                    hoSo.getThuTuc().getTenThuTuc(), hoSo.getTrangThai(), hoSo.getNgayNop(), hoSo.getHanGiaiQuyet(),
                    hoSo.getNgayTao(), hoSo.getNgaySua());
        }
    }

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
                              List<ThongTinTep> tepDinhKem, List<SuKienHoSo> lichSu) {

        public static HoSoChiTiet tao(HoSo hoSo, List<ThongTinTep> tepDinhKem, List<SuKienHoSo> lichSu) {
            ThuTuc thuTuc = hoSo.getThuTuc();
            return new HoSoChiTiet(hoSo.getId(), hoSo.getMaHoSo(), hoSo.getTrangThai(), thuTuc.getMaThuTuc(),
                    thuTuc.getTenThuTuc(), thuTuc.getSoNgayXuLy(), hoSo.getPhienBanBieuMau(), thuTuc.getBieuMauJson(),
                    thuTuc.getGiayToYeuCau(), hoSo.getDuLieuToKhai(), hoSo.getNgayNop(), hoSo.getHanGiaiQuyet(),
                    hoSo.getNgayTao(), hoSo.getNgaySua(), tepDinhKem, lichSu);
        }
    }
}
