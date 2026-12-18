/*
 * Truy vấn TBL-002, luôn lọc theo chủ hồ sơ (chống IDOR). Bản khóa dòng (SELECT … FOR UPDATE) dùng khi nộp để chặn
 * nộp hai lần đồng thời (DD-API-CIT-007 SQL-01).
 */
package vn.tthc.citizen.repo;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.tthc.citizen.domain.HoSo;

public interface HoSoRepository extends JpaRepository<HoSo, UUID>, JpaSpecificationExecutor<HoSo> {

    Optional<HoSo> findByIdAndApplicantId(UUID id, UUID applicantId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from HoSo a where a.id = :id and a.applicantId = :applicantId")
    Optional<HoSo> findForUpdate(@Param("id") UUID id, @Param("applicantId") UUID applicantId);
}
