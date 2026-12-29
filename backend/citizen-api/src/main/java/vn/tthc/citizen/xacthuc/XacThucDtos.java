/* Dữ liệu vào của API đăng ký, dùng chung cho controller và XacThucService. Tên thuộc tính cũng là tên trường JSON. */
package vn.tthc.citizen.xacthuc;

import java.util.Locale;

public final class XacThucDtos {

    private XacThucDtos() {
    }

    public record YeuCauDangKy(String hoTen, String soCccd, String soDienThoai, String email, String matKhau,
                               Integer maTinh, String tenTinh, Integer maXa, String tenXa,
                               String diaChiChiTiet) {
        public YeuCauDangKy {
            hoTen = catKhoangTrang(hoTen);
            soCccd = catKhoangTrang(soCccd);
            soDienThoai = catKhoangTrang(soDienThoai);
            email = email == null ? null : email.trim().toLowerCase(Locale.ROOT);
            tenTinh = catKhoangTrang(tenTinh);
            tenXa = catKhoangTrang(tenXa);
            diaChiChiTiet = catKhoangTrang(diaChiChiTiet);
        }
        private static String catKhoangTrang(String s) { return s == null ? null : s.trim(); }
    }
}
