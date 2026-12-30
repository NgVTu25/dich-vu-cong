/** Xử lý hồ sơ của cán bộ: tiếp nhận (API-OFF-008); phê duyệt, từ chối, yêu cầu bổ sung (API-OFF-009). */
package vn.tthc.officer.hoso;

import vn.tthc.officer.common.CurrentUser;
import vn.tthc.officer.doichieu.KiemTraThongTinCoBan;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.tthc.officer.common.ApiException;
import vn.tthc.officer.hoso.HoSoDtos.HoSoChiTiet;

@Service
public class XuLyHoSoService {

    private static final Logger log = LoggerFactory.getLogger(XuLyHoSoService.class);

    private final NamedParameterJdbcTemplate jdbc;
    private final TraCuuHoSoService traCuuHoSoService;
    private final KiemTraThongTinCoBan kiemTraThongTinCoBan;

    public XuLyHoSoService(NamedParameterJdbcTemplate jdbc, TraCuuHoSoService traCuuHoSoService,
                           KiemTraThongTinCoBan kiemTraThongTinCoBan) {
        this.jdbc = jdbc;
        this.traCuuHoSoService = traCuuHoSoService;
        this.kiemTraThongTinCoBan = kiemTraThongTinCoBan;
    }

    @Transactional(timeout = 5)
    public HoSoChiTiet tiepNhan(UUID id) {
        UUID maCanBo = CurrentUser.layMaNguoiDung();
        Map<String, Object> thamSo = taoThamSo(id, maCanBo, "RECEIVE", TrangThaiHoSo.SUBMITTED, TrangThaiHoSo.IN_REVIEW, null);
        // Điều kiện SUBMITTED chặn hai cán bộ tiếp nhận cùng lúc.
        int soDongCapNhat = jdbc.update("""
                UPDATE HO_SO
                   SET TRANG_THAI = :trangThaiSau, ID_CAN_BO = :maCanBo, NGAY_SUA = :thoiDiem, NGUOI_SUA = :maCanBo
                 WHERE ID = :id AND TRANG_THAI = :trangThaiTruoc""", thamSo);
        baoLoiHoacGhiLichSu(id, soDongCapNhat, thamSo);
        log.info("application.received id={} by={}", id, maCanBo);
        return traCuuHoSoService.layChiTiet(id);
    }

    /** Mọi cán bộ đều được ra quyết định, không chỉ người đã tiếp nhận (QA-48). */
    @Transactional(timeout = 5)
    public HoSoChiTiet raQuyetDinh(UUID id, String quyetDinh, String ghiChu) {
        TrangThaiHoSo trangThaiSau = switch (quyetDinh) {
            case "APPROVE" -> TrangThaiHoSo.APPROVED;
            case "REJECT" -> TrangThaiHoSo.REJECTED;
            case "REQUEST_SUPPLEMENT" -> TrangThaiHoSo.NEED_SUPPLEMENT;
            default -> throw new IllegalArgumentException("Quyết định không hợp lệ: " + quyetDinh);
        };
        if (trangThaiSau == TrangThaiHoSo.APPROVED) {
            kiemTraTruocKhiPheDuyet(id);
        }
        UUID maCanBo = CurrentUser.layMaNguoiDung();
        Map<String, Object> thamSo = taoThamSo(id, maCanBo, quyetDinh, TrangThaiHoSo.IN_REVIEW, trangThaiSau, ghiChu);
        // Điều kiện IN_REVIEW chặn hai cán bộ ra quyết định cùng lúc.
        int soDongCapNhat = jdbc.update("""
                UPDATE HO_SO
                   SET TRANG_THAI = :trangThaiSau, GHI_CHU_CAN_BO = :ghiChu, NGAY_SUA = :thoiDiem, NGUOI_SUA = :maCanBo
                 WHERE ID = :id AND TRANG_THAI = :trangThaiTruoc""", thamSo);
        baoLoiHoacGhiLichSu(id, soDongCapNhat, thamSo);
        log.info("application.decided id={} decision={} by={}", id, quyetDinh, maCanBo);
        return traCuuHoSoService.layChiTiet(id);
    }

    /** Hồ sơ không ở IN_REVIEW thì bỏ qua, câu UPDATE phía sau báo lỗi trạng thái. */
    private void kiemTraTruocKhiPheDuyet(UUID id) {
        // Khóa dòng để trạng thái không đổi giữa lúc kiểm tra và câu UPDATE phía sau.
        // Chỉ lọc theo ID: lọc thêm trạng thái thì không chờ khóa khi hồ sơ đang được tiếp nhận.
        var hoSo = jdbc.queryForList("""
                SELECT h.TRANG_THAI, jsonb_path_exists(t.ANH_XA_DIEN_SAN,
                           '$.subjects[*] ? (@.self == true && @.source == "CONG_DAN")') AS CO_ANH_XA
                  FROM HO_SO h
                  JOIN THU_TUC t ON t.ID = h.ID_THU_TUC
                 WHERE h.ID = :id
                   FOR UPDATE OF h""", Map.of("id", id));
        if (hoSo.isEmpty() || !"IN_REVIEW".equals(hoSo.get(0).get("TRANG_THAI"))) return;
        // Thiếu ánh xạ thì không kiểm tra được người nộp, nên không cho duyệt.
        if (!Boolean.TRUE.equals(hoSo.get(0).get("CO_ANH_XA"))) {
            throw new IllegalStateException("approval.mapping.missing id=" + id);
        }
        // Kê khai theo danh sách thì người đứng tên là người đại diện (khóa "danhSach" trong ánh xạ).
        jdbc.query("""
                SELECT k.CCCD_KHAI, h.DU_LIEU_TO_KHAI ->> k.KHOA_HO_TEN AS HO_TEN_KHAI,
                       r.SO_CCCD, r.HO_TEN
                  FROM HO_SO h
                  JOIN THU_TUC t ON t.ID = h.ID_THU_TUC
                 CROSS JOIN LATERAL jsonb_path_query(t.ANH_XA_DIEN_SAN,
                       '$.subjects[*] ? (@.self == true && @.source == "CONG_DAN")') AS d (DOI_TUONG)
                 CROSS JOIN LATERAL (SELECT CASE WHEN h.DU_LIEU_TO_KHAI ->> 'truongHop' = 'THEO_DANH_SACH'
                       THEN d.DOI_TUONG -> 'danhSach' END AS KHOA) n
                 CROSS JOIN LATERAL (SELECT
                       trim(h.DU_LIEU_TO_KHAI ->> coalesce(n.KHOA ->> 'idKey', d.DOI_TUONG ->> 'idKey')) AS CCCD_KHAI,
                       coalesce(n.KHOA ->> 'hoTenKey', jsonb_path_query_first(d.DOI_TUONG,
                           '$.fields[*] ? (@.column == "HO_TEN").key') #>> '{}') AS KHOA_HO_TEN) k
                  LEFT JOIN CONG_DAN r ON r.SO_CCCD = k.CCCD_KHAI
                 WHERE h.ID = :id""", Map.of("id", id), rs -> {
            var ketQua = kiemTraThongTinCoBan.kiemTra(rs.getString("cccd_khai"), rs.getString("ho_ten_khai"),
                    null, rs.getString("so_cccd"), rs.getString("ho_ten"), null, false);
            if (!ketQua.khop()) {
                throw ApiException.tao(HttpStatus.BAD_REQUEST, "MSG-E021", String.join(", ", ketQua.truongLech()));
            }
        });
    }

    private static Map<String, Object> taoThamSo(UUID id, UUID maCanBo, String thaoTac, TrangThaiHoSo trangThaiTruoc,
                                                 TrangThaiHoSo trangThaiSau, String ghiChu) {
        Map<String, Object> thamSo = new HashMap<>(Map.of("id", id, "maCanBo", maCanBo, "thaoTac", thaoTac,
                "trangThaiTruoc", trangThaiTruoc.name(), "trangThaiSau", trangThaiSau.name(),
                "thoiDiem", Timestamp.from(Instant.now()), "maLichSu", UUID.randomUUID()));
        thamSo.put("ghiChu", ghiChu);
        return thamSo;
    }

    private void baoLoiHoacGhiLichSu(UUID id, int soDongCapNhat, Map<String, Object> thamSo) {
        if (soDongCapNhat == 0) {
            traCuuHoSoService.layChiTiet(id); // 404 MSG-E010 khi không có hồ sơ hoặc hồ sơ còn là DRAFT
            throw ApiException.tao(HttpStatus.CONFLICT, "MSG-E011");
        }
        jdbc.update("""
                INSERT INTO LICH_SU_HO_SO (ID, ID_HO_SO, ID_NGUOI_THUC_HIEN, THAO_TAC, TRANG_THAI_TRUOC, TRANG_THAI_SAU,
                                           GHI_CHU, NGAY_TAO, NGUOI_TAO, NGAY_SUA, NGUOI_SUA)
                VALUES (:maLichSu, :id, :maCanBo, :thaoTac, :trangThaiTruoc, :trangThaiSau,
                        :ghiChu, :thoiDiem, :maCanBo, :thoiDiem, :maCanBo)""", thamSo);
    }
}
