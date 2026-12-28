/* Truy vấn bảng TEP_HO_SO: tệp luôn tìm kèm hồ sơ chứa nó. */
package vn.tthc.citizen.repo;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.tthc.citizen.domain.TepHoSo;

public interface TepHoSoRepository extends JpaRepository<TepHoSo, UUID> {

    Optional<TepHoSo> findByIdAndIdHoSo(UUID id, UUID idHoSo);

    /** Chỉ đếm tệp tải sau lần nộp gần nhất: tệp đã nộp không xóa được nên không tính vào giới hạn. */
    @Query("""
            select count(t) from TepHoSo t join HoSo h on h.id = t.idHoSo
             where h.id = :idHoSo and t.maGiayTo = :maGiayTo and (h.ngayNop is null or t.ngayTai > h.ngayNop)""")
    int demTepLuotNay(@Param("idHoSo") UUID idHoSo, @Param("maGiayTo") String maGiayTo);

    List<TepHoSo> findByIdHoSoOrderByNgayTaiAscIdAsc(UUID idHoSo);

    @Query("select t.khoaLuuTru from TepHoSo t")
    Set<String> layMoiKhoaLuuTru();

    @Query("select distinct t.maGiayTo from TepHoSo t where t.idHoSo = :idHoSo")
    Set<String> layMaGiayToDaDinhKem(@Param("idHoSo") UUID idHoSo);
}
