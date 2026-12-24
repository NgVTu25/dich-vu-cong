/* TBL-002 – Hồ sơ của người dân, kể cả bản nháp. Không ghi log duLieuToKhai vì chứa dữ liệu cá nhân. */
package vn.tthc.citizen.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.hibernate.annotations.DynamicUpdate;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

// @DynamicUpdate: chỉ ghi cột đã đổi, để thao tác chạy song song không ghi đè TRANG_THAI bằng giá trị cũ.
@Entity
@DynamicUpdate
@Table(name = "HO_SO")
public class HoSo {

    @Id
    @Column(name = "ID")
    private UUID id = UUID.randomUUID();

    @Column(name = "MA_HO_SO", unique = true, length = 30)
    private String maHoSo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ID_THU_TUC", nullable = false)
    private ThuTuc thuTuc;

    @Column(name = "ID_NGUOI_NOP", nullable = false)
    private UUID idNguoiNop;

    @Enumerated(EnumType.STRING)
    @Column(name = "TRANG_THAI", nullable = false, length = 30)
    private TrangThaiHoSo trangThai = TrangThaiHoSo.DRAFT;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "DU_LIEU_TO_KHAI", nullable = false)
    private String duLieuToKhai;

    @Column(name = "PHIEN_BAN_BIEU_MAU", nullable = false)
    private int phienBanBieuMau;

    @Column(name = "NGAY_NOP")
    private Instant ngayNop;

    @Column(name = "HAN_GIAI_QUYET")
    private LocalDate hanGiaiQuyet;

    @Column(name = "NGAY_TAO", nullable = false)
    private Instant ngayTao;

    @Column(name = "NGUOI_TAO", nullable = false)
    private UUID nguoiTao;

    @Column(name = "NGAY_SUA", nullable = false)
    private Instant ngaySua;

    @Column(name = "NGUOI_SUA", nullable = false)
    private UUID nguoiSua;

    protected HoSo() {
    }

    public static HoSo taoNhap(ThuTuc thuTuc, UUID idNguoiNop, String duLieuToKhai, Instant thoiDiem) {
        HoSo hoSo = new HoSo();
        hoSo.thuTuc = thuTuc;
        hoSo.idNguoiNop = idNguoiNop;
        hoSo.duLieuToKhai = duLieuToKhai;
        hoSo.phienBanBieuMau = thuTuc.getPhienBan();
        hoSo.ngayTao = thoiDiem;
        hoSo.nguoiTao = idNguoiNop;
        hoSo.capNhatNgaySua(idNguoiNop, thoiDiem);
        return hoSo;
    }

    public void capNhatToKhai(String duLieuToKhai, UUID nguoiSua, Instant thoiDiem) {
        this.duLieuToKhai = duLieuToKhai;
        capNhatNgaySua(nguoiSua, thoiDiem);
    }

    public void nop(String maHoSo, LocalDate hanGiaiQuyet, UUID nguoiSua, Instant thoiDiem) {
        this.maHoSo = maHoSo;
        this.hanGiaiQuyet = hanGiaiQuyet;
        this.ngayNop = thoiDiem;
        this.trangThai = TrangThaiHoSo.SUBMITTED;
        capNhatNgaySua(nguoiSua, thoiDiem);
    }

    public void capNhatNgaySua(UUID nguoiSua, Instant thoiDiem) {
        this.nguoiSua = nguoiSua;
        this.ngaySua = thoiDiem;
    }

    public UUID getId() { return id; }
    public String getMaHoSo() { return maHoSo; }
    public ThuTuc getThuTuc() { return thuTuc; }
    public TrangThaiHoSo getTrangThai() { return trangThai; }
    public String getDuLieuToKhai() { return duLieuToKhai; }
    public int getPhienBanBieuMau() { return phienBanBieuMau; }
    public Instant getNgayNop() { return ngayNop; }
    public LocalDate getHanGiaiQuyet() { return hanGiaiQuyet; }
    public Instant getNgayTao() { return ngayTao; }
    public Instant getNgaySua() { return ngaySua; }
}
