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

    /**
     * Có tài khoản nào trùng CCCD, tên đăng nhập hoặc email (không phân biệt hoa thường) không.
     * Tham số null được bỏ qua: truy vấn sinh tự động sẽ đổi null thành "IS NULL"
     * và khớp nhầm mọi tài khoản không có email/CCCD.
     */
    default boolean existsBySoCanCuocCongDanOrTenDangNhapOrEmailIgnoreCase(
            String soCanCuocCongDan,
            String tenDangNhap,
            String email
    ) {
        return (soCanCuocCongDan != null && existsBySoCanCuocCongDan(soCanCuocCongDan))
                || (tenDangNhap != null && existsByTenDangNhap(tenDangNhap))
                || (email != null && existsByEmailIgnoreCase(email));
    }

    boolean existsBySoCanCuocCongDan(String soCanCuocCongDan);

    boolean existsByTenDangNhap(String tenDangNhap);

    boolean existsByEmailIgnoreCase(String email);
}
