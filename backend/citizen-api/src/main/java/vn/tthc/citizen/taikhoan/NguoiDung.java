/**
 * Ánh xạ thực thể người dùng trong hệ thống.
 * Mật khẩu được lưu dưới dạng mã băm BCrypt.
 */
package vn.tthc.citizen.taikhoan;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.DynamicUpdate;

@Entity
@Table(name = "NGUOI_DUNG")
@DynamicUpdate // chỉ ghi cột đã đổi, không chép lại cột cũ
public class NguoiDung {

    @Id
    @Column(name = "ID")
    private UUID maNguoiDung = UUID.randomUUID();

    @Column(name = "TEN_DANG_NHAP", nullable = false, unique = true, length = 64)
    private String tenDangNhap;

    @Column(name = "MAT_KHAU_BAM", nullable = false)
    private String matKhauBam;

    @Column(name = "HO_TEN", nullable = false)
    private String hoTen;

    @Enumerated(EnumType.STRING)
    @Column(name = "VAI_TRO", nullable = false)
    private VaiTro vaiTro;

    @Column(name = "SO_CCCD", length = 12)
    private String soCanCuocCongDan;

    @Column(name = "EMAIL")
    private String email;

    @Column(name = "SO_DIEN_THOAI")
    private String soDienThoai;

    @Column(name = "DON_VI")
    private String donVi;

    @Column(name = "MA_TINH")
    private Integer maTinh;

    @Column(name = "TEN_TINH")
    private String tenTinh;

    @Column(name = "MA_XA")
    private Integer maXa;

    @Column(name = "TEN_XA")
    private String tenXa;

    @Column(name = "DIA_CHI_CHI_TIET")
    private String diaChiChiTiet;

    @Enumerated(EnumType.STRING)
    @Column(name = "TRANG_THAI", nullable = false)
    private TrangThaiNguoiDung trangThai = TrangThaiNguoiDung.ACTIVE;

    @Column(name = "ID_NGUOI_DUYET")
    private UUID maNguoiDuyet;

    @Column(name = "NGAY_DUYET")
    private Instant ngayDuyet;

    @Column(name = "GHI_CHU_DUYET")
    private String ghiChuDuyet;

    @Column(name = "NGAY_TAO", nullable = false)
    private Instant ngayTao = Instant.now();

    @Column(name = "NGUOI_TAO", nullable = false)
    private UUID nguoiTao;

    @Column(name = "NGAY_SUA", nullable = false)
    private Instant ngaySua = ngayTao;

    @Column(name = "NGUOI_SUA", nullable = false)
    private UUID nguoiSua;

    protected NguoiDung() {
    }

    public NguoiDung(
            String tenDangNhap,
            String matKhauBam,
            String hoTen,
            VaiTro vaiTro
    ) {
        this.tenDangNhap = tenDangNhap;
        this.matKhauBam = matKhauBam;
        this.hoTen = hoTen;
        this.vaiTro = vaiTro;
        // Mặc định người dùng tự tạo tài khoản; cán bộ tạo hộ thì gọi setNguoiTao để ghi đè.
        setNguoiTao(maNguoiDung);
    }

    // Getter

    public UUID getMaNguoiDung() {
        return maNguoiDung;
    }

    public String getTenDangNhap() {
        return tenDangNhap;
    }

    public String getMatKhauBam() {
        return matKhauBam;
    }

    public String getHoTen() {
        return hoTen;
    }

    public VaiTro getVaiTro() {
        return vaiTro;
    }

    public String getSoCanCuocCongDan() {
        return soCanCuocCongDan;
    }

    public String getEmail() {
        return email;
    }

    public String getSoDienThoai() {
        return soDienThoai;
    }

    public String getDonVi() {
        return donVi;
    }

    public Integer getMaTinh() {
        return maTinh;
    }

    public String getTenTinh() {
        return tenTinh;
    }

    public Integer getMaXa() {
        return maXa;
    }

    public String getTenXa() {
        return tenXa;
    }

    public String getDiaChiChiTiet() {
        return diaChiChiTiet;
    }

    public TrangThaiNguoiDung getTrangThai() {
        return trangThai;
    }

    public UUID getMaNguoiDuyet() {
        return maNguoiDuyet;
    }

    public Instant getNgayDuyet() {
        return ngayDuyet;
    }

    public String getGhiChuDuyet() {
        return ghiChuDuyet;
    }

    public Instant getNgayTao() {
        return ngayTao;
    }

    public UUID getNguoiTao() {
        return nguoiTao;
    }

    public Instant getNgaySua() {
        return ngaySua;
    }

    public UUID getNguoiSua() {
        return nguoiSua;
    }

    // Setter

    public void setSoCanCuocCongDan(String soCanCuocCongDan) {
        this.soCanCuocCongDan = soCanCuocCongDan;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public void setSoDienThoai(String soDienThoai) {
        this.soDienThoai = soDienThoai;
    }

    public void setTrangThai(TrangThaiNguoiDung trangThai) {
        this.trangThai = trangThai;
    }

    public void setDiaChi(
            Integer maTinh,
            String tenTinh,
            Integer maXa,
            String tenXa,
            String diaChiChiTiet
    ) {
        this.maTinh = maTinh;
        this.tenTinh = tenTinh;
        this.maXa = maXa;
        this.tenXa = tenXa;
        this.diaChiChiTiet = diaChiChiTiet;
    }

    public void setNguoiTao(UUID maNguoiDung) {
        this.nguoiTao = maNguoiDung;
        this.nguoiSua = maNguoiDung;
    }

    /** Dùng lại tài khoản đã bị từ chối cho lần đăng ký mới: chờ duyệt lại từ đầu. */
    public void dangKyLai(String matKhauBam, String hoTen) {
        this.matKhauBam = matKhauBam;
        this.hoTen = hoTen;
        this.trangThai = TrangThaiNguoiDung.PENDING;
        capNhatThongTinDuyet(null, null, null);
        capNhatNgaySua(maNguoiDung);
        this.ngayTao = ngaySua; // cán bộ xem cột này là ngày đăng ký
    }

    public void capNhatThongTinDuyet(
            UUID maNguoiDuyet,
            Instant ngayDuyet,
            String ghiChuDuyet
    ) {
        this.maNguoiDuyet = maNguoiDuyet;
        this.ngayDuyet = ngayDuyet;
        this.ghiChuDuyet = ghiChuDuyet;
    }

    public void suaLienHe(String email, String soDienThoai) {
        this.email = email;
        this.soDienThoai = soDienThoai;
        capNhatNgaySua(maNguoiDung);
    }

    public void doiMatKhau(String matKhauBam) {
        this.matKhauBam = matKhauBam;
        capNhatNgaySua(maNguoiDung);
    }

    public void capNhatNgaySua(UUID nguoiSua) {
        this.nguoiSua = nguoiSua;
        this.ngaySua = Instant.now();
    }
}
