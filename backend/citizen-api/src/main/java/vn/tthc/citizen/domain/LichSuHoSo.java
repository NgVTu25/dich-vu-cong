/* TBL-004 – Lịch sử hồ sơ: chỉ thêm, mỗi thao tác một dòng. */
package vn.tthc.citizen.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "LICH_SU_HO_SO")
public class LichSuHoSo {

    public static final String THAO_TAC_TAO = "CREATE";
    public static final String THAO_TAC_NOP = "SUBMIT";
    public static final String THAO_TAC_NOP_BO_SUNG = "RESUBMIT";

    @Id
    @Column(name = "ID")
    private UUID id = UUID.randomUUID();

    @Column(name = "ID_HO_SO", nullable = false)
    private UUID idHoSo;

    @Column(name = "ID_NGUOI_THUC_HIEN", nullable = false)
    private UUID idNguoiThucHien;

    @Column(name = "THAO_TAC", nullable = false, length = 30)
    private String thaoTac;

    @Enumerated(EnumType.STRING)
    @Column(name = "TRANG_THAI_TRUOC", length = 30)
    private TrangThaiHoSo trangThaiTruoc;

    @Enumerated(EnumType.STRING)
    @Column(name = "TRANG_THAI_SAU", nullable = false, length = 30)
    private TrangThaiHoSo trangThaiSau;

    @Column(name = "GHI_CHU")
    private String ghiChu;

    @Column(name = "NGAY_TAO", nullable = false)
    private Instant ngayTao;

    @Column(name = "NGUOI_TAO", nullable = false)
    private UUID nguoiTao;

    @Column(name = "NGAY_SUA", nullable = false)
    private Instant ngaySua;

    @Column(name = "NGUOI_SUA", nullable = false)
    private UUID nguoiSua;

    protected LichSuHoSo() {
    }

    public static LichSuHoSo tao(UUID idHoSo, UUID idNguoiThucHien, String thaoTac,
                                 TrangThaiHoSo trangThaiTruoc, TrangThaiHoSo trangThaiSau, String ghiChu,
                                 Instant thoiDiem) {
        LichSuHoSo lichSu = new LichSuHoSo();
        lichSu.idHoSo = idHoSo;
        lichSu.idNguoiThucHien = idNguoiThucHien;
        lichSu.thaoTac = thaoTac;
        lichSu.trangThaiTruoc = trangThaiTruoc;
        lichSu.trangThaiSau = trangThaiSau;
        lichSu.ghiChu = ghiChu;
        lichSu.ngayTao = thoiDiem;
        lichSu.nguoiTao = idNguoiThucHien;
        lichSu.ngaySua = thoiDiem;
        lichSu.nguoiSua = idNguoiThucHien;
        return lichSu;
    }
}
