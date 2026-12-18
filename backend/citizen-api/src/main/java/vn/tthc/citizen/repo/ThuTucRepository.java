/* Truy vấn TBL-008: thủ tục theo mã và danh sách thủ tục đang hoạt động. */
package vn.tthc.citizen.repo;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.tthc.citizen.domain.ThuTuc;

public interface ThuTucRepository extends JpaRepository<ThuTuc, UUID> {
    Optional<ThuTuc> findByCode(String code);

    List<ThuTuc> findByActiveTrueOrderByNameAsc();

    boolean existsByCode(String code);
}
