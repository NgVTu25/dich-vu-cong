/* Truy vấn bảng HO_SO, luôn lọc theo người nộp để không đọc được hồ sơ của người khác. */
package vn.tthc.citizen.repo;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.tthc.citizen.domain.HoSo;

public interface HoSoRepository extends JpaRepository<HoSo, UUID>, JpaSpecificationExecutor<HoSo> {

    /** Lấy kèm thủ tục trong cùng câu lệnh, tránh thêm một truy vấn cho mỗi thủ tục. */
    @Override
    @EntityGraph(attributePaths = "thuTuc")
    Page<HoSo> findAll(Specification<HoSo> dieuKien, Pageable trang);

    Optional<HoSo> findByIdAndIdNguoiNop(UUID id, UUID idNguoiNop);

    /** SELECT … FOR UPDATE: lưu nháp, xóa tệp và nộp cùng một hồ sơ phải chạy lần lượt. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select h from HoSo h where h.id = :id and h.idNguoiNop = :idNguoiNop")
    Optional<HoSo> timVaKhoa(@Param("id") UUID id, @Param("idNguoiNop") UUID idNguoiNop);

    /** Trả 0 khi hồ sơ không còn là nháp; trả 1 thì dòng bị khóa đến hết transaction nên không thể nộp chen vào. */
    @Modifying
    @Query("""
            update HoSo h set h.ngaySua = :thoiDiem, h.nguoiSua = :nguoiSua
             where h.id = :id and h.trangThai = vn.tthc.citizen.domain.TrangThaiHoSo.DRAFT""")
    int capNhatNgaySuaNeuLaNhap(@Param("id") UUID id, @Param("nguoiSua") UUID nguoiSua, @Param("thoiDiem") Instant thoiDiem);
}
