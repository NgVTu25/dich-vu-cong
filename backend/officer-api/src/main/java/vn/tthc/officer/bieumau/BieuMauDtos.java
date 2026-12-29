/* Dữ liệu vào/ra của API-OFF-016..019. Tên thuộc tính cũng là tên trường JSON. */
package vn.tthc.officer.bieumau;

import com.fasterxml.jackson.annotation.JsonRawValue;
import java.time.Instant;
import java.util.List;
import tools.jackson.databind.JsonNode;

public final class BieuMauDtos {

    private BieuMauDtos() {
    }

    public record ThuTucBieuMau(String maThuTuc, String tenThuTuc, List<PhienBanTomTat> danhSachPhienBan) {}

    public record PhienBanTomTat(int phienBan, String trangThai, String tenNguoiTao, Instant ngayTao) {}

    // @JsonRawValue: cột JSONB đã là JSON, không có nó sẽ ra chuỗi JSON bị escape.
    public record PhienBanChiTiet(int phienBan, String trangThai, @JsonRawValue String bieuMau) {}

    public record YeuCauLuuBieuMau(JsonNode bieuMau) {}

    public record KetQuaLuuBieuMau(int phienBan) {}
}
