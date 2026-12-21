/**
 * Truy vấn bảng NGUOI_DUNG: tìm tài khoản và kiểm tra trùng CCCD, tên đăng nhập hoặc email.
 */
package vn.tthc.citizen.repo;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.tthc.citizen.domain.NguoiDung;

public interface NguoiDungRepository extends JpaRepository<NguoiDung, UUID> {

    Optional<NguoiDung> findByTenDangNhap(String tenDangNhap);

    boolean existsBySoCanCuocCongDanOrTenDangNhapOrEmailIgnoreCase(
            String soCanCuocCongDan,
            String tenDangNhap,
            String email
    );
}
