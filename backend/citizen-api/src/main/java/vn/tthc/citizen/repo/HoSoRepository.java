/* Truy vấn bảng HO_SO, luôn lọc theo người nộp để không đọc được hồ sơ của người khác. */
package vn.tthc.citizen.repo;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.tthc.citizen.domain.HoSo;

public interface HoSoRepository extends JpaRepository<HoSo, UUID> {

    Optional<HoSo> findByIdAndIdNguoiNop(UUID id, UUID idNguoiNop);

    /** SELECT … FOR UPDATE: lưu nháp, xóa tệp và nộp cùng một hồ sơ phải chạy lần lượt. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select h from HoSo h where h.id = :id and h.idNguoiNop = :idNguoiNop")
    Optional<HoSo> timVaKhoa(@Param("id") UUID id, @Param("idNguoiNop") UUID idNguoiNop);
}
