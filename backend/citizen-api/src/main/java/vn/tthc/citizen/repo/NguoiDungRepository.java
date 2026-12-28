/**
 * Truy vấn bảng NGUOI_DUNG: tìm tài khoản và kiểm tra trùng CCCD, tên đăng nhập hoặc email.
 */
package vn.tthc.citizen.repo;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;
import vn.tthc.citizen.domain.NguoiDung;

public interface NguoiDungRepository extends JpaRepository<NguoiDung, UUID> {

    Optional<NguoiDung> findByTenDangNhap(String tenDangNhap);

    /**
     * Tính trước một lần sai, lần thứ 5 liên tiếp thì khóa 15 phút. Trả 0 khi tài khoản đang bị khóa.
     * Phải gọi trước khi so mật khẩu để nhiều request cùng lúc không thử được quá 5 mật khẩu.
     */
    @Transactional
    @Modifying
    @Query(nativeQuery = true, value = """
            UPDATE NGUOI_DUNG
               SET SO_LAN_DANG_NHAP_SAI = CASE WHEN KHOA_DANG_NHAP_DEN IS NULL THEN SO_LAN_DANG_NHAP_SAI + 1 ELSE 1 END,
                   KHOA_DANG_NHAP_DEN = CASE WHEN KHOA_DANG_NHAP_DEN IS NULL AND SO_LAN_DANG_NHAP_SAI >= 4
                                             THEN now() + INTERVAL '15 minutes' END
             WHERE ID = :maNguoiDung AND (KHOA_DANG_NHAP_DEN IS NULL OR KHOA_DANG_NHAP_DEN <= now())""")
    int tinhLanDangNhapSai(@Param("maNguoiDung") UUID maNguoiDung);

    @Transactional
    @Modifying
    @Query(nativeQuery = true, value = """
            UPDATE NGUOI_DUNG SET SO_LAN_DANG_NHAP_SAI = 0, KHOA_DANG_NHAP_DEN = NULL WHERE ID = :maNguoiDung""")
    void xoaLanDangNhapSai(@Param("maNguoiDung") UUID maNguoiDung);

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
