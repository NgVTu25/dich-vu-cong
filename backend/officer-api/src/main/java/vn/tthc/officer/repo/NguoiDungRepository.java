/**
 * Truy vấn bảng NGUOI_DUNG cho phân hệ cán bộ.
 */
package vn.tthc.officer.repo;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.tthc.officer.domain.NguoiDung;

public interface NguoiDungRepository extends JpaRepository<NguoiDung, UUID> {

    Optional<NguoiDung> findByTenDangNhap(String tenDangNhap);
}
