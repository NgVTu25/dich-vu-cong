/*
 * Truy vấn TBL-003: tệp chỉ hợp lệ khi thuộc đúng hồ sơ (DD-API-CIT-005); các mã giấy tờ đã có tệp (DD-API-CIT-007
 * SQL-02).
 */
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

    Optional<TepHoSo> findByIdAndApplicationId(UUID id, UUID applicationId);

    List<TepHoSo> findByApplicationIdOrderByUploadedAtAscIdAsc(UUID applicationId);

    @Query("select distinct d.docCode from TepHoSo d where d.applicationId = :applicationId")
    Set<String> findDocCodes(@Param("applicationId") UUID applicationId);
}
