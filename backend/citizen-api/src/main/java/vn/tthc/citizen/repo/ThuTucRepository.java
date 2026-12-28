/* Truy vấn bảng THU_TUC: danh mục và chi tiết thủ tục đang áp dụng. */
package vn.tthc.citizen.repo;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import vn.tthc.citizen.domain.ThuTuc;
import vn.tthc.citizen.web.ThuTucDtos.ThuTucTomTat;

public interface ThuTucRepository extends JpaRepository<ThuTuc, UUID> {

    /** SQL-01: không đọc BIEU_MAU_JSON vì biểu mẫu nặng mà danh mục không dùng. */
    @Query("""
            select new vn.tthc.citizen.web.ThuTucDtos$ThuTucTomTat(t.maThuTuc, t.maQuocGia, t.tenThuTuc, t.linhVuc,
                   t.coQuanGiaiQuyet, t.soNgayXuLy, t.lePhi, t.giayToYeuCau)
              from ThuTuc t
             where t.dangApDung = true
             order by t.maThuTuc
            """)
    List<ThuTucTomTat> layDanhSachDangApDung();

    /** Biểu mẫu của một phiên bản (TBL-015); khóa ngoại FK_HO_SO_BIEU_MAU bảo đảm hồ sơ nào cũng có. */
    @Query(value = "SELECT BIEU_MAU_JSON::text FROM BIEU_MAU_THU_TUC WHERE ID_THU_TUC = :idThuTuc AND PHIEN_BAN = :phienBan",
            nativeQuery = true)
    String layBieuMau(UUID idThuTuc, int phienBan);

    /** Phiên bản đã từng áp dụng (không phải bản nháp) mới được gắn vào hồ sơ. */
    @Query(value = """
            SELECT count(*) > 0 FROM BIEU_MAU_THU_TUC
             WHERE ID_THU_TUC = :idThuTuc AND PHIEN_BAN = :phienBan AND TRANG_THAI <> 'DRAFT'""", nativeQuery = true)
    boolean coPhienBanDaApDung(UUID idThuTuc, int phienBan);

    /** SQL-02. */
    Optional<ThuTuc> findByMaThuTucAndDangApDungTrue(String maThuTuc);
}
