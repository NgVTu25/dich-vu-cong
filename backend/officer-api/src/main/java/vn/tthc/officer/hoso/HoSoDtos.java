/** Dữ liệu vào, ra của API hồ sơ phía cán bộ. Tên thuộc tính cũng là tên trường JSON. */
package vn.tthc.officer.hoso;

import com.fasterxml.jackson.annotation.JsonRawValue;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class HoSoDtos {

    private HoSoDtos() {}

    public record HoSoTomTat(UUID id, String maHoSo, String maThuTuc, String tenThuTuc, String hoTenNguoiNop,
                             String soCccdNguoiNop, Instant ngayNop, LocalDate hanGiaiQuyet, String trangThai,
                             String tenCanBoXuLy) {}

    public record ThongTinTep(UUID id, String maGiayTo, String tenTep, String loaiTep, long dungLuong, Instant ngayTai) {}

    public record SuKienHoSo(String thaoTac, String trangThaiTruoc, String trangThaiSau, String tenNguoiThucHien,
                             String ghiChu, Instant ngayTao) {}

    // @JsonRawValue: cột JSONB đã là JSON, không có nó sẽ ra chuỗi JSON bị escape.
    public record HoSoChiTiet(UUID id, String maHoSo, String trangThai, String maThuTuc, String tenThuTuc, int soNgayXuLy,
                              int phienBanBieuMau, @JsonRawValue String bieuMau, @JsonRawValue String giayToYeuCau,
                              @JsonRawValue String duLieuToKhai, Instant ngayNop, LocalDate hanGiaiQuyet,
                              Instant ngayTao, Instant ngaySua, String hoTenNguoiNop, String soCccdNguoiNop,
                              UUID idCanBoXuLy, String tenCanBoXuLy, String ghiChuCanBo,
                              List<ThongTinTep> tepDinhKem, List<SuKienHoSo> lichSu) {}

    // Bộ lọc đi trong thân request vì từ khóa có thể là số CCCD, không được nằm trên URL.
    public record YeuCauTimKiem(String trangThai, String maThuTuc, String tuKhoa, String trang, String kichThuoc) {}

    public record YeuCauQuyetDinh(String quyetDinh, String ghiChu) {}
}
