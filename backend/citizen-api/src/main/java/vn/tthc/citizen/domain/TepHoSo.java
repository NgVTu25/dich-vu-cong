/* TBL-003 – Thông tin tệp đính kèm. Nội dung nằm trên SeaweedFS; tên gốc chỉ để hiển thị. */
package vn.tthc.citizen.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "TEP_HO_SO")
public class TepHoSo {

    @Id
    @Column(name = "ID")
    private UUID id = UUID.randomUUID();

    @Column(name = "ID_HO_SO", nullable = false)
    private UUID idHoSo;

    @Column(name = "MA_GIAY_TO", nullable = false, length = 50)
    private String maGiayTo;

    @Column(name = "TEN_TEP", nullable = false)
    private String tenTep;

    @Column(name = "LOAI_TEP", nullable = false, length = 100)
    private String loaiTep;

    @Column(name = "DUNG_LUONG", nullable = false)
    private long dungLuong;

    @Column(name = "KHOA_LUU_TRU", nullable = false, length = 500)
    private String khoaLuuTru;

    @Column(name = "ID_NGUOI_TAI", nullable = false)
    private UUID idNguoiTai;

    @Column(name = "NGAY_TAI", nullable = false)
    private Instant ngayTai;

    @Column(name = "NGAY_TAO", nullable = false)
    private Instant ngayTao;

    @Column(name = "NGUOI_TAO", nullable = false)
    private UUID nguoiTao;

    @Column(name = "NGAY_SUA", nullable = false)
    private Instant ngaySua;

    @Column(name = "NGUOI_SUA", nullable = false)
    private UUID nguoiSua;

    protected TepHoSo() {
    }

    public static TepHoSo tao(UUID idHoSo, String maGiayTo, String tenTep, String loaiTep, String duoiTep,
                              long dungLuong, UUID idNguoiTai, Instant thoiDiem) {
        TepHoSo tep = new TepHoSo();
        tep.idHoSo = idHoSo;
        tep.maGiayTo = maGiayTo;
        tep.tenTep = tenTep;
        tep.loaiTep = loaiTep;
        tep.dungLuong = dungLuong;
        tep.khoaLuuTru = "applications/" + idHoSo + "/" + tep.id + "." + duoiTep;
        tep.idNguoiTai = idNguoiTai;
        tep.ngayTai = thoiDiem;
        tep.ngayTao = thoiDiem;
        tep.nguoiTao = idNguoiTai;
        tep.ngaySua = thoiDiem;
        tep.nguoiSua = idNguoiTai;
        return tep;
    }

    public UUID getId() { return id; }
    public String getMaGiayTo() { return maGiayTo; }
    public String getTenTep() { return tenTep; }
    public String getLoaiTep() { return loaiTep; }
    public long getDungLuong() { return dungLuong; }
    public String getKhoaLuuTru() { return khoaLuuTru; }
    public Instant getNgayTai() { return ngayTai; }
}
