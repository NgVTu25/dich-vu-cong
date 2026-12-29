/** DTO duyệt tài khoản người dân (API-OFF-005, 006, 007, 011). */
package vn.tthc.officer.taikhoan;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import vn.tthc.officer.doichieu.DoiChieuDtos.MucDoiChieu;
import vn.tthc.officer.doichieu.DoiChieuDtos.TongHopDoiChieu;

public final class TaiKhoanCongDanDtos {

    private TaiKhoanCongDanDtos() {}

    public record TaiKhoanTomTat(UUID id, String hoTen, String soCccd, String soDienThoai, String email, Instant ngayTao,
                                 String trangThai, boolean coDuLieuDanCu) {}

    public record TaiKhoan(UUID id, String hoTen, String soCccd, String soDienThoai, String email, Integer maTinh,
                           String tenTinh, Integer maXa, String tenXa, String diaChiChiTiet,
                           Instant ngayTao, String trangThai, String tenNguoiDuyet, Instant ngayDuyet,
                           String ghiChuDuyet) {}

    public record DuLieuDanCu(String soCccd, String hoTen, LocalDate ngaySinh, String gioiTinh, String quocTich,
                              String danToc, String queQuan, String diaChiThuongTru, String noiOHienTai,
                              String soCccdChuHo, String hoTenChuHo, String quanHeVoiChuHo) {}

    public record TaiKhoanChiTiet(TaiKhoan taiKhoan, DuLieuDanCu duLieuDanCu, TongHopDoiChieu tongHop, List<MucDoiChieu> mucDoiChieu,
                                  boolean khopThongTinCoBan, List<String> truongLech) {}

    public record KetQuaTuDongTuChoi(int soDaKiemTra, int soBiTuChoi, List<String> soCccdBiTuChoi) {}

    public record YeuCauXetDuyet(String quyetDinh, String ghiChu) {}
}
