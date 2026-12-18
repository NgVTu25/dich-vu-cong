/* Truy vấn TBL-001: tìm tài khoản, kiểm tra trùng CCCD và email không phân biệt hoa thường (DD-API-CIT-001, 012). */
package vn.tthc.citizen.repo;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.tthc.citizen.domain.NguoiDung;

public interface NguoiDungRepository extends JpaRepository<NguoiDung, UUID> {
    Optional<NguoiDung> findByUsername(String username);

    boolean existsByCitizenIdOrUsernameOrEmailIgnoreCase(String citizenId, String username, String email);

    boolean existsByEmailIgnoreCaseAndIdNot(String email, UUID id);
}
