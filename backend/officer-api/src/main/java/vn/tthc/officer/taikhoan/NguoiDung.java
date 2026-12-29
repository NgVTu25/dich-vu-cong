/** Tài khoản NGUOI_DUNG phía cán bộ: chỉ đọc, chỉ ánh xạ các cột cần cho đăng nhập. */
package vn.tthc.officer.taikhoan;

import jakarta.persistence.*;
import java.util.UUID;

@Entity
@Table(name = "NGUOI_DUNG")
public class NguoiDung {

    @Id @Column(name = "ID") private UUID maNguoiDung;
    @Column(name = "TEN_DANG_NHAP") private String tenDangNhap;
    @Column(name = "MAT_KHAU_BAM") private String matKhauBam;
    @Column(name = "HO_TEN") private String hoTen;
    @Enumerated(EnumType.STRING) @Column(name = "VAI_TRO") private VaiTro vaiTro;
    @Column(name = "EMAIL") private String email;
    @Column(name = "SO_DIEN_THOAI") private String soDienThoai;
    @Column(name = "DON_VI") private String donVi;
    @Enumerated(EnumType.STRING) @Column(name = "TRANG_THAI") private TrangThaiNguoiDung trangThai;

    public UUID getMaNguoiDung() { return maNguoiDung; }
    public String getTenDangNhap() { return tenDangNhap; }
    public String getMatKhauBam() { return matKhauBam; }
    public String getHoTen() { return hoTen; }
    public VaiTro getVaiTro() { return vaiTro; }
    public String getEmail() { return email; }
    public String getSoDienThoai() { return soDienThoai; }
    public String getDonVi() { return donVi; }
    public TrangThaiNguoiDung getTrangThai() { return trangThai; }
}
