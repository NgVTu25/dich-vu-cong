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

    int countByIdHoSoAndMaGiayTo(UUID idHoSo, String maGiayTo);

    List<TepHoSo> findByIdHoSoOrderByNgayTaiAscIdAsc(UUID idHoSo);

    @Query("select distinct t.maGiayTo from TepHoSo t where t.idHoSo = :idHoSo")
    Set<String> layMaGiayToDaDinhKem(@Param("idHoSo") UUID idHoSo);
}
