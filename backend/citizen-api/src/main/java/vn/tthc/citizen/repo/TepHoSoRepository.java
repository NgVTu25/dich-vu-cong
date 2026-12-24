/* Truy vấn bảng TEP_HO_SO: tệp luôn tìm kèm hồ sơ chứa nó. */
package vn.tthc.citizen.repo;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.tthc.citizen.domain.TepHoSo;

public interface TepHoSoRepository extends JpaRepository<TepHoSo, UUID> {

    Optional<TepHoSo> findByIdAndIdHoSo(UUID id, UUID idHoSo);

    List<TepHoSo> findByIdHoSoOrderByNgayTaiAscIdAsc(UUID idHoSo);
}
