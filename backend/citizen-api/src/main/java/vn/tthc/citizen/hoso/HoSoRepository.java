/* Truy vấn bảng HO_SO, luôn lọc theo người nộp để không đọc được hồ sơ của người khác. */
package vn.tthc.citizen.hoso;

import vn.tthc.citizen.thutuc.ThuTuc;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.tthc.citizen.hoso.HoSoDtos.HoSoTomTat;

public interface HoSoRepository extends JpaRepository<HoSo, UUID> {

    /** Chỉ lấy cột cần hiển thị, vì biểu mẫu và tờ khai nặng hàng chục KB mỗi dòng. Tham số null là không lọc. */
    @Query("""
            select new vn.tthc.citizen.hoso.HoSoDtos$HoSoTomTat(h.id, h.maHoSo, t.maThuTuc, t.tenThuTuc, h.trangThai,
                   h.ngayNop, h.hanGiaiQuyet, h.ngayTao, h.ngaySua, t.choLuuNhap)
              from HoSo h join h.thuTuc t
             where h.idNguoiNop = :idNguoiNop
               and (:trangThai is null or h.trangThai = :trangThai)
               and (:maThuTuc is null or t.maThuTuc = :maThuTuc)
               and (:maHoSo is null or h.maHoSo = :maHoSo)
             order by h.ngayTao desc, h.id""")
    Page<HoSoTomTat> layDanhSach(@Param("idNguoiNop") UUID idNguoiNop, @Param("trangThai") TrangThaiHoSo trangThai,
                                 @Param("maThuTuc") String maThuTuc, @Param("maHoSo") String maHoSo, Pageable trang);

    Optional<HoSo> findByIdAndIdNguoiNop(UUID id, UUID idNguoiNop);

    /** SELECT … FOR UPDATE: lưu nháp, xóa tệp và nộp cùng một hồ sơ phải chạy lần lượt. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select h from HoSo h where h.id = :id and h.idNguoiNop = :idNguoiNop")
    Optional<HoSo> timVaKhoa(@Param("id") UUID id, @Param("idNguoiNop") UUID idNguoiNop);

    /** Trả 0 khi hồ sơ không còn được sửa; trả 1 thì dòng bị khóa đến hết transaction nên không thể nộp chen vào. */
    @Modifying
    @Query("""
            update HoSo h set h.ngaySua = :thoiDiem, h.nguoiSua = :nguoiSua
             where h.id = :id and h.trangThai in (vn.tthc.citizen.hoso.TrangThaiHoSo.DRAFT,
                   vn.tthc.citizen.hoso.TrangThaiHoSo.NEED_SUPPLEMENT)""")
    int capNhatNgaySuaNeuDuocSua(@Param("id") UUID id, @Param("nguoiSua") UUID nguoiSua, @Param("thoiDiem") Instant thoiDiem);

    boolean existsByIdNguoiNopAndThuTucAndTrangThai(UUID idNguoiNop, ThuTuc thuTuc, TrangThaiHoSo trangThai);

    /** Khóa tư vấn của PostgreSQL, tự nhả khi giao dịch kết thúc; không cần dòng nào có sẵn để khóa. */
    @Query(value = "SELECT count(*) FROM (SELECT pg_advisory_xact_lock(hashtextextended(:khoa, 0))) k", nativeQuery = true)
    long khoaTaoNhap(String khoa);

    /** Đang có, hoặc là nháp người dân đã xóa (còn dòng APPLICATION_DELETE trong nhật ký). */
    @Query(value = "SELECT EXISTS (SELECT 1 FROM HO_SO WHERE ID = :id) OR EXISTS (SELECT 1 FROM NHAT_KY_THAO_TAC"
            + " WHERE ID_DOI_TUONG = :id AND THAO_TAC = 'APPLICATION_DELETE')", nativeQuery = true)
    boolean daTungCo(UUID id);
}
