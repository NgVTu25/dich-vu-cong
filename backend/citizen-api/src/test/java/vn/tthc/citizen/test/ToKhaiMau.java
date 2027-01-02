/* Tờ khai đủ ô bắt buộc của 4 thủ tục, dùng cho test nộp hồ sơ. */
package vn.tthc.citizen.test;

import java.time.LocalDate;

public final class ToKhaiMau {

    private ToKhaiMau() {
    }

    public static String cua(String maThuTuc) {
        String toKhai = switch (maThuTuc) {
            case "TAM_TRU" -> "{\"tinhThanhPho\":\"Mẫu\",\"xaPhuongDacKhu\":\"Mẫu\",\"coQuanThucHien\":\"Mẫu\",\"thuTuc\":\"DANG_KY_TAM_TRU\",\"hinhThucLapHo\":\"LAP_HO_MOI\",\"truongHop\":\"NHAN_KHAU_HO\",\"doiTuongKhai\":\"CHINH_CHU\",\"hoTen\":\"Mẫu\",\"ngaySinh\":\"1990-05-20\",\"gioiTinh\":\"NAM\",\"soDinhDanh\":\"001090000001\",\"tinhTamTru\":\"Mẫu\",\"xaTamTru\":\"Mẫu\",\"diaChiTamTru\":\"Mẫu\",\"noiThuongTru\":\"Mẫu\",\"dienChoO\":\"NHA_CUA_MINH\",\"tamTruTuNgay\":\"%NGAY%\",\"hoTenChuHo\":\"Mẫu\",\"quanHeChuHo\":\"CHU_HO\",\"soDdcnChuHo\":\"001090000001\",\"noiDungDeNghi\":\"Mẫu\",\"thoiHanTamTruDenNgay\":\"%NGAY%\",\"hinhThucNhanKetQua\":\"NHAN_TRUC_TIEP\",\"camKet\":true}";
            case "THUONG_TRU" -> "{\"tinhThanhPho\":\"Mẫu\",\"xaPhuongDacKhu\":\"Mẫu\",\"coQuanThucHien\":\"Mẫu\",\"thuTuc\":\"DANG_KY_THUONG_TRU\",\"hinhThucLapHo\":\"LAP_HO_MOI\",\"truongHop\":\"NHAN_KHAU\",\"doiTuongKhai\":\"CHINH_CHU\",\"hoTen\":\"Mẫu\",\"ngaySinh\":\"1990-05-20\",\"gioiTinh\":\"NAM\",\"soDinhDanh\":\"001090000001\",\"tinhThuongTru\":\"Mẫu\",\"xaThuongTru\":\"Mẫu\",\"diaChiThuongTru\":\"Mẫu\",\"dienChoO\":\"NHA_CUA_MINH\",\"hoTenChuHo\":\"Mẫu\",\"quanHeChuHo\":\"CHU_HO\",\"soDdcnChuHo\":\"001090000001\",\"noiDungDeNghi\":\"Mẫu\",\"hinhThucNhanKetQua\":\"NHAN_TRUC_TIEP\",\"camKet\":true}";
            case "TAM_VANG" -> "{\"loaiNoiCuTru\":\"THUONG_TRU\",\"tinhThanhPho\":\"Mẫu\",\"xaPhuongDacKhu\":\"Mẫu\",\"coQuanThucHien\":\"CA_XA_PHU_DONG\",\"hoTen\":\"Mẫu\",\"ngaySinh\":\"1990-05-20\",\"gioiTinh\":\"NAM\",\"quocTich\":\"Mẫu\",\"soDdcn\":\"001090000001\",\"tinhCuTru\":\"Mẫu\",\"dienTamVang\":\"DIEM_D\",\"noiDen\":\"TRONG_NUOC\",\"tinhNoiDen\":\"Mẫu\",\"xaNoiDen\":\"Mẫu\",\"diaChiNoiDen\":\"Mẫu\",\"tamVangTuNgay\":\"%NGAY%\",\"tamVangDenNgay\":\"%NGAY%\",\"lyDoTamVang\":\"Mẫu\",\"hinhThucNhanThongBao\":\"CONG_THONG_TIN\",\"hinhThucNhanKetQua\":\"NHAN_TRUC_TIEP\"}";
            case "GPLX" -> "{\"loaiDichVu\":\"CAP_DOI\",\"coQuanTiepNhan\":\"CSGT_HN\",\"diaDiemTiepNhan\":\"VPDK_HN\",\"lyDoCapDoi\":\"PHU_HOP_THONG_TIN\",\"soGplx\":\"001090000001\",\"hoTen\":\"Mẫu\",\"ngaySinh\":\"1990-05-20\",\"soCccd\":\"001090000001\",\"loaiGksk\":\"GKSK_DIEN_TU\",\"soGkskDienTu\":\"Mẫu\",\"hoTenLienHe\":\"Mẫu\",\"soDienThoaiLienHe\":\"0912345678\",\"thuDienTu\":\"a@example.vn\",\"camKet\":true}";
            default -> "{}";
        };
        return toKhai.replace("%NGAY%", LocalDate.now().plusDays(30).toString());
    }
}
