/** Đọc nhật ký thao tác cho màn tra cứu (API-OFF-020). */
package vn.tthc.officer.nhatky;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.tthc.officer.common.KetQuaTrang;
import vn.tthc.officer.nhatky.NhatKyDtos.NhatKy;

@Service
public class TraCuuNhatKyService {

    private final NamedParameterJdbcTemplate jdbc;

    public TraCuuNhatKyService(NamedParameterJdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Transactional(readOnly = true, timeout = 5)
    public KetQuaTrang<NhatKy> layDanhSach(String nguoi, ThaoTac thaoTac, Instant tuLuc, Instant denLuc,
                                           int trang, int kichThuoc) {
        String dieuKien = " WHERE k.THOI_DIEM >= :tuLuc AND k.THOI_DIEM < :denLuc";
        if (thaoTac != null) dieuKien += " AND k.THAO_TAC = :thaoTac";
        // Tên đăng nhập của người dân là số CCCD nên không đưa vào phần tìm; position để % và _ không là ký tự đại diện.
        if (!nguoi.isEmpty()) {
            dieuKien += "\n" + """
                     AND EXISTS (SELECT 1 FROM NGUOI_DUNG n
                          WHERE (n.ID = k.ID_NGUOI_THUC_HIEN OR (k.LOAI_DOI_TUONG = 'ACCOUNT' AND n.ID = k.ID_DOI_TUONG))
                            AND position(lower(:nguoi) IN lower(concat_ws(' ', n.HO_TEN,
                                  CASE WHEN n.VAI_TRO <> 'CITIZEN' THEN n.TEN_DANG_NHAP END))) > 0)""";
        }
        Map<String, Object> thamSo = new HashMap<>();
        thamSo.put("tuLuc", Timestamp.from(tuLuc));
        thamSo.put("denLuc", Timestamp.from(denLuc));
        thamSo.put("thaoTac", thaoTac == null ? null : thaoTac.name());
        thamSo.put("nguoi", nguoi);
        thamSo.put("kichThuoc", kichThuoc);
        thamSo.put("viTriBatDau", (long) trang * kichThuoc);
        List<NhatKy> danhSach = jdbc.query("""
                SELECT k.ID, k.THOI_DIEM, k.THAO_TAC, k.LOAI_DOI_TUONG, k.CHI_TIET,
                       th.HO_TEN AS TEN_NGUOI_THUC_HIEN, th.VAI_TRO AS VAI_TRO_NGUOI_THUC_HIEN,
                       COALESCE(tk.HO_TEN, h.MA_HO_SO, dv.TEN_DON_VI) AS TEN_DOI_TUONG
                  FROM NHAT_KY_THAO_TAC k
                  LEFT JOIN NGUOI_DUNG th ON th.ID = k.ID_NGUOI_THUC_HIEN
                  LEFT JOIN NGUOI_DUNG tk ON k.LOAI_DOI_TUONG = 'ACCOUNT' AND tk.ID = k.ID_DOI_TUONG
                  LEFT JOIN HO_SO h ON k.LOAI_DOI_TUONG = 'APPLICATION' AND h.ID = k.ID_DOI_TUONG
                  LEFT JOIN DON_VI dv ON k.LOAI_DOI_TUONG = 'UNIT' AND dv.ID = k.ID_DOI_TUONG
                %s
                 ORDER BY k.THOI_DIEM DESC, k.ID DESC
                 LIMIT :kichThuoc OFFSET :viTriBatDau""".formatted(dieuKien), thamSo, (rs, i) -> new NhatKy(
                rs.getObject("id", UUID.class), rs.getTimestamp("thoi_diem").toInstant(), rs.getString("thao_tac"),
                rs.getString("ten_nguoi_thuc_hien"), rs.getString("vai_tro_nguoi_thuc_hien"),
                rs.getString("loai_doi_tuong"), rs.getString("ten_doi_tuong"), rs.getString("chi_tiet")));
        Long tongSo = jdbc.queryForObject("SELECT count(*) FROM NHAT_KY_THAO_TAC k" + dieuKien, thamSo, Long.class);
        return KetQuaTrang.tao(danhSach, trang, kichThuoc, tongSo == null ? 0 : tongSo);
    }
}
