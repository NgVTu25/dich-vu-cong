/* Truy vấn TBL-007: bản ghi dân cư của người đăng nhập, theo số CCCD (DD-API-CIT-010 SQL-01). */
package vn.tthc.citizen.repo;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.tthc.citizen.domain.CongDan;

public interface CongDanRepository extends JpaRepository<CongDan, String> {

    @Query("SELECT r FROM CongDan r, NguoiDung u WHERE u.citizenId = r.citizenId AND u.id = :userId")
    Optional<CongDan> findByUserId(@Param("userId") UUID userId);
}
