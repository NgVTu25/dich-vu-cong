/* Đếm hồ sơ cho màn hình thống kê (F-OFF-009); chỉ trả số đếm, không trả nội dung hồ sơ. */
package vn.tthc.officer.thongke;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ThongKeService {

    // Khóa dạng chuỗi: enum TrangThaiHoSo của officer-api cố ý không có DRAFT.
    private static final List<String> TRANG_THAI =
            List.of("DRAFT", "SUBMITTED", "IN_REVIEW", "NEED_SUPPLEMENT", "APPROVED", "REJECTED");

    public record ThongKeThuTuc(String maThuTuc, String tenThuTuc, Map<String, Long> theoTrangThai, long tongSo) {}

    private final NamedParameterJdbcTemplate jdbc;

    public ThongKeService(NamedParameterJdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Transactional(readOnly = true, timeout = 5)
    public List<ThongKeThuTuc> layThongKeHoSo() {
        Map<String, String> tenTheoMa = new LinkedHashMap<>();
        Map<String, Map<String, Long>> soTheoMa = new LinkedHashMap<>();
        jdbc.query("""
                SELECT t.MA_THU_TUC, t.TEN_THU_TUC, h.TRANG_THAI, count(h.ID) AS SO_LUONG
                  FROM THU_TUC t
                  LEFT JOIN HO_SO h ON h.ID_THU_TUC = t.ID
                 WHERE t.DANG_AP_DUNG OR h.ID IS NOT NULL
                 GROUP BY t.MA_THU_TUC, t.TEN_THU_TUC, h.TRANG_THAI
                 ORDER BY t.MA_THU_TUC""", rs -> {
            String ma = rs.getString("ma_thu_tuc");
            tenTheoMa.put(ma, rs.getString("ten_thu_tuc"));
            Map<String, Long> so = soTheoMa.computeIfAbsent(ma, k -> {
                Map<String, Long> khoiTao = new LinkedHashMap<>();
                TRANG_THAI.forEach(trangThai -> khoiTao.put(trangThai, 0L));
                return khoiTao;
            });
            String trangThai = rs.getString("trang_thai");
            if (trangThai != null) so.put(trangThai, rs.getLong("so_luong"));
        });
        List<ThongKeThuTuc> ketQua = new ArrayList<>();
        soTheoMa.forEach((ma, so) -> ketQua.add(new ThongKeThuTuc(ma, tenTheoMa.get(ma), so,
                so.values().stream().mapToLong(Long::longValue).sum())));
        return ketQua;
    }
}
