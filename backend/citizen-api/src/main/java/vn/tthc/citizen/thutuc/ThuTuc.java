/* TBL-008 – Thủ tục hành chính, kèm biểu mẫu Form.io và danh sách giấy tờ cần nộp. */
package vn.tthc.citizen.thutuc;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "THU_TUC")
public class ThuTuc {

    @Id
    @Column(name = "ID")
    private UUID id;

    @Column(name = "MA_THU_TUC", nullable = false, unique = true, length = 50)
    private String maThuTuc;

    @Column(name = "MA_QUOC_GIA", length = 20)
    private String maQuocGia;

    @Column(name = "TEN_THU_TUC", nullable = false)
    private String tenThuTuc;

    @Column(name = "LINH_VUC", nullable = false)
    private String linhVuc;

    @Column(name = "CO_QUAN_GIAI_QUYET", nullable = false)
    private String coQuanGiaiQuyet;

    @Column(name = "SO_NGAY_XU_LY", nullable = false)
    private int soNgayXuLy;

    @Column(name = "LE_PHI")
    private String lePhi;

    @Column(name = "CAN_CU_PHAP_LY")
    private String canCuPhapLy;

    @Column(name = "MO_TA")
    private String moTa;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "BIEU_MAU_JSON", nullable = false)
    private String bieuMauJson;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "GIAY_TO_YEU_CAU", nullable = false)
    private String giayToYeuCau;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "ANH_XA_DIEN_SAN")
    private String anhXaDienSan;

    @Column(name = "DANG_AP_DUNG", nullable = false)
    private boolean dangApDung;

    @Column(name = "PHIEN_BAN", nullable = false)
    private int phienBan;

    @Column(name = "CHO_LUU_NHAP", nullable = false)
    private boolean choLuuNhap;

    protected ThuTuc() {
    }

    public String getMaThuTuc() { return maThuTuc; }
    public String getMaQuocGia() { return maQuocGia; }
    public String getTenThuTuc() { return tenThuTuc; }
    public String getLinhVuc() { return linhVuc; }
    public String getCoQuanGiaiQuyet() { return coQuanGiaiQuyet; }
    public int getSoNgayXuLy() { return soNgayXuLy; }
    public String getLePhi() { return lePhi; }
    public String getCanCuPhapLy() { return canCuPhapLy; }
    public String getMoTa() { return moTa; }
    public String getBieuMauJson() { return bieuMauJson; }
    public String getGiayToYeuCau() { return giayToYeuCau; }
    public String getAnhXaDienSan() { return anhXaDienSan; }
    public boolean isDangApDung() { return dangApDung; }
    public UUID getId() { return id; }
    public int getPhienBan() { return phienBan; }
    public boolean isChoLuuNhap() { return choLuuNhap; }
}
