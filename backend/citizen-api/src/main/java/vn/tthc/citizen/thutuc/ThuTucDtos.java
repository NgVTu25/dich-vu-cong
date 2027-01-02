/* Dữ liệu trả về của API-CIT-014, API-CIT-015. Tên thuộc tính cũng là tên trường JSON. */
package vn.tthc.citizen.thutuc;

import com.fasterxml.jackson.annotation.JsonRawValue;

public final class ThuTucDtos {

    private ThuTucDtos() {
    }

    // @JsonRawValue: cột JSONB đã là JSON, không có nó sẽ ra chuỗi JSON bị escape.
    public record ThuTucTomTat(String maThuTuc, String maQuocGia, String tenThuTuc, String linhVuc, String coQuanGiaiQuyet,
                               int soNgayXuLy, String lePhi, @JsonRawValue String giayToYeuCau) {}

    public record ThuTucChiTiet(String maThuTuc, String maQuocGia, String tenThuTuc, String linhVuc, String coQuanGiaiQuyet,
                                int soNgayXuLy, String lePhi, @JsonRawValue String giayToYeuCau,
                                String canCuPhapLy, String moTa, @JsonRawValue String bieuMau, int phienBanBieuMau,
                                boolean choLuuNhap) {

        public static ThuTucChiTiet tao(ThuTuc thuTuc) {
            return new ThuTucChiTiet(thuTuc.getMaThuTuc(), thuTuc.getMaQuocGia(), thuTuc.getTenThuTuc(),
                    thuTuc.getLinhVuc(), thuTuc.getCoQuanGiaiQuyet(), thuTuc.getSoNgayXuLy(), thuTuc.getLePhi(),
                    thuTuc.getGiayToYeuCau(), thuTuc.getCanCuPhapLy(), thuTuc.getMoTa(), thuTuc.getBieuMauJson(), thuTuc.getPhienBan(),
                    thuTuc.isChoLuuNhap());
        }
    }
}
