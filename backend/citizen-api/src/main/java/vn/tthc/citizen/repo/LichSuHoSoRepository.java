/* Truy vấn TBL-004: lịch sử của một hồ sơ (DD-API-CIT-009 SQL-02). */
package vn.tthc.citizen.repo;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.tthc.citizen.domain.LichSuHoSo;

public interface LichSuHoSoRepository extends JpaRepository<LichSuHoSo, UUID> {

    List<LichSuHoSo> findByApplicationIdOrderByCreatedAtAscIdAsc(UUID applicationId);
}
