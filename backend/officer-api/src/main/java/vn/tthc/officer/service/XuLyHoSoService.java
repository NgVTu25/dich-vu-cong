/** Xử lý hồ sơ của cán bộ: tiếp nhận (F-OFF-003, API-OFF-008). */
package vn.tthc.officer.service;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.tthc.officer.security.CurrentUser;
import vn.tthc.officer.web.ApiException;
import vn.tthc.officer.web.HoSoDtos.HoSoChiTiet;

@Service
public class XuLyHoSoService {

    private static final Logger log = LoggerFactory.getLogger(XuLyHoSoService.class);

    private final NamedParameterJdbcTemplate jdbc;
    private final TraCuuHoSoService traCuuHoSoService;

    public XuLyHoSoService(NamedParameterJdbcTemplate jdbc, TraCuuHoSoService traCuuHoSoService) {
        this.jdbc = jdbc;
        this.traCuuHoSoService = traCuuHoSoService;
    }

    @Transactional(timeout = 5)
    public HoSoChiTiet tiepNhan(UUID id) {
        UUID maCanBo = CurrentUser.layMaNguoiDung();
        Map<String, Object> thamSo = Map.of("id", id, "maCanBo", maCanBo,
                "thoiDiem", Timestamp.from(Instant.now()), "maLichSu", UUID.randomUUID());
        // Điều kiện SUBMITTED chặn hai cán bộ tiếp nhận cùng lúc.
        int soDongCapNhat = jdbc.update("""
                UPDATE HO_SO
                   SET TRANG_THAI = 'IN_REVIEW', ID_CAN_BO = :maCanBo, NGAY_SUA = :thoiDiem, NGUOI_SUA = :maCanBo
                 WHERE ID = :id AND TRANG_THAI = 'SUBMITTED'""", thamSo);
        if (soDongCapNhat == 0) {
            traCuuHoSoService.layChiTiet(id); // 404 MSG-E010 khi không có hồ sơ hoặc hồ sơ còn là DRAFT
            throw ApiException.tao(HttpStatus.CONFLICT, "MSG-E011");
        }
        jdbc.update("""
                INSERT INTO LICH_SU_HO_SO (ID, ID_HO_SO, ID_NGUOI_THUC_HIEN, THAO_TAC, TRANG_THAI_TRUOC, TRANG_THAI_SAU,
                                           NGAY_TAO, NGUOI_TAO, NGAY_SUA, NGUOI_SUA)
                VALUES (:maLichSu, :id, :maCanBo, 'RECEIVE', 'SUBMITTED', 'IN_REVIEW',
                        :thoiDiem, :maCanBo, :thoiDiem, :maCanBo)""", thamSo);
        log.info("application.received id={} by={}", id, maCanBo);
        return traCuuHoSoService.layChiTiet(id);
    }
}
