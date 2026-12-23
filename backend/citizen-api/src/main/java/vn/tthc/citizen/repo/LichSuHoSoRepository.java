/* Truy vấn bảng LICH_SU_HO_SO. */
package vn.tthc.citizen.repo;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.tthc.citizen.domain.LichSuHoSo;
import vn.tthc.citizen.web.HoSoDtos.SuKienHoSo;

public interface LichSuHoSoRepository extends JpaRepository<LichSuHoSo, UUID> {

    /** DD-API-CIT-009 SQL-02. */
    @Query("""
            select new vn.tthc.citizen.web.HoSoDtos$SuKienHoSo(l.thaoTac, l.trangThaiTruoc, l.trangThaiSau,
                   n.hoTen, l.ghiChu, l.ngayTao)
              from LichSuHoSo l join NguoiDung n on n.maNguoiDung = l.idNguoiThucHien
             where l.idHoSo = :idHoSo
             order by l.ngayTao, l.id
            """)
    List<SuKienHoSo> layTheoHoSo(@Param("idHoSo") UUID idHoSo);
}
