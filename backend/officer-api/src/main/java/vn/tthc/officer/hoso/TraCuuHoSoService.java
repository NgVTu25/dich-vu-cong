/** Tra cứu hồ sơ phía cán bộ (F-OFF-002, F-OFF-004). Mọi câu đọc đều loại hồ sơ DRAFT. */
package vn.tthc.officer.hoso;

import java.io.InputStream;
import vn.tthc.officer.common.CurrentUser;
import vn.tthc.officer.tep.LuuTruS3Service;
import static vn.tthc.officer.common.DocCot.layThoiDiem;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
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
import vn.tthc.officer.hoso.HoSoDtos.HoSoTomTat;
import vn.tthc.officer.hoso.HoSoDtos.SuKienHoSo;
import vn.tthc.officer.hoso.HoSoDtos.ThongTinTep;
import vn.tthc.officer.common.KetQuaTrang;

@Service
public class TraCuuHoSoService {

    private static final Logger log = LoggerFactory.getLogger(TraCuuHoSoService.class);

    private final NamedParameterJdbcTemplate jdbc;
    private final LuuTruS3Service luuTruS3Service;

    public TraCuuHoSoService(NamedParameterJdbcTemplate jdbc, LuuTruS3Service luuTruS3Service) {
        this.jdbc = jdbc;
        this.luuTruS3Service = luuTruS3Service;
    }

    public record NoiDungTep(String tenTep, String loaiTep, InputStream noiDung) {}

    private record ThongTinLuuTru(String tenTep, String loaiTep, String khoaLuuTru) {}

    /** trangThai null: lấy mọi trạng thái trừ DRAFT; maThuTuc, tuKhoa rỗng: không lọc. */
    @Transactional(readOnly = true, timeout = 5)
    public KetQuaTrang<HoSoTomTat> layDanhSach(TrangThaiHoSo trangThai, String maThuTuc, String tuKhoa, int trang, int kichThuoc) {
        String nguon = """
                  FROM HO_SO h
                  JOIN THU_TUC t ON t.ID = h.ID_THU_TUC
                  JOIN NGUOI_DUNG n ON n.ID = h.ID_NGUOI_NOP
                  LEFT JOIN NGUOI_DUNG cb ON cb.ID = h.ID_CAN_BO
                 WHERE\s""" + (trangThai == null ? "h.TRANG_THAI <> 'DRAFT'" : "h.TRANG_THAI = :trangThai");
        if (!maThuTuc.isEmpty()) nguon += " AND t.MA_THU_TUC = :maThuTuc";
        // position thay cho LIKE để ký tự % và _ người dùng gõ không thành ký tự đại diện.
        if (!tuKhoa.isEmpty()) {
            nguon += " AND position(lower(:tuKhoa) IN lower(concat_ws(' ', h.MA_HO_SO, n.SO_CCCD, n.HO_TEN))) > 0";
        }
        Map<String, Object> thamSo = new HashMap<>();
        thamSo.put("trangThai", trangThai == null ? null : trangThai.name());
        thamSo.put("maThuTuc", maThuTuc);
        thamSo.put("tuKhoa", tuKhoa);
        thamSo.put("kichThuoc", kichThuoc);
        thamSo.put("viTriBatDau", (long) trang * kichThuoc);
        List<HoSoTomTat> danhSach = jdbc.query("""
                SELECT h.ID, h.MA_HO_SO, h.TRANG_THAI, h.NGAY_NOP, h.HAN_GIAI_QUYET, t.MA_THU_TUC, t.TEN_THU_TUC,
                       n.HO_TEN AS HO_TEN_NGUOI_NOP, n.SO_CCCD AS SO_CCCD_NGUOI_NOP, cb.HO_TEN AS TEN_CAN_BO_XU_LY
                %s
                 ORDER BY h.HAN_GIAI_QUYET ASC NULLS LAST, h.NGAY_NOP ASC, h.ID
                 LIMIT :kichThuoc OFFSET :viTriBatDau""".formatted(nguon), thamSo, (rs, i) -> new HoSoTomTat(
                rs.getObject("id", UUID.class), rs.getString("ma_ho_so"), rs.getString("ma_thu_tuc"),
                rs.getString("ten_thu_tuc"), rs.getString("ho_ten_nguoi_nop"), rs.getString("so_cccd_nguoi_nop"),
                layThoiDiem(rs, "ngay_nop"), rs.getObject("han_giai_quyet", LocalDate.class),
                rs.getString("trang_thai"), rs.getString("ten_can_bo_xu_ly")));
        Long tongSo = jdbc.queryForObject("SELECT count(*) " + nguon, thamSo, Long.class);
        return KetQuaTrang.tao(danhSach, trang, kichThuoc, tongSo == null ? 0 : tongSo);
    }

    @Transactional(readOnly = true, timeout = 5)
    public HoSoChiTiet layChiTiet(UUID id) {
        Map<String, Object> thamSo = Map.of("id", id);
        List<ThongTinTep> tepDinhKem = jdbc.query("""
                SELECT ID, MA_GIAY_TO, TEN_TEP, LOAI_TEP, DUNG_LUONG, NGAY_TAI
                  FROM TEP_HO_SO WHERE ID_HO_SO = :id
                 ORDER BY NGAY_TAI, ID""", thamSo, (rs, i) -> new ThongTinTep(rs.getObject("id", UUID.class),
                rs.getString("ma_giay_to"), rs.getString("ten_tep"), rs.getString("loai_tep"),
                rs.getLong("dung_luong"), layThoiDiem(rs, "ngay_tai")));
        List<SuKienHoSo> lichSu = jdbc.query("""
                SELECT l.THAO_TAC, l.TRANG_THAI_TRUOC, l.TRANG_THAI_SAU, l.GHI_CHU, l.NGAY_TAO, n.HO_TEN
                  FROM LICH_SU_HO_SO l JOIN NGUOI_DUNG n ON n.ID = l.ID_NGUOI_THUC_HIEN
                 WHERE l.ID_HO_SO = :id
                 ORDER BY l.NGAY_TAO, l.ID""", thamSo, (rs, i) -> new SuKienHoSo(rs.getString("thao_tac"),
                rs.getString("trang_thai_truoc"), rs.getString("trang_thai_sau"), rs.getString("ho_ten"),
                rs.getString("ghi_chu"), layThoiDiem(rs, "ngay_tao")));
        return jdbc.query("""
                SELECT h.*, t.MA_THU_TUC, t.TEN_THU_TUC, t.SO_NGAY_XU_LY, b.BIEU_MAU_JSON, t.GIAY_TO_YEU_CAU,
                       n.HO_TEN AS HO_TEN_NGUOI_NOP, n.SO_CCCD AS SO_CCCD_NGUOI_NOP, cb.HO_TEN AS TEN_CAN_BO_XU_LY
                  FROM HO_SO h
                  JOIN THU_TUC t ON t.ID = h.ID_THU_TUC
                  JOIN BIEU_MAU_THU_TUC b ON b.ID_THU_TUC = h.ID_THU_TUC AND b.PHIEN_BAN = h.PHIEN_BAN_BIEU_MAU
                  JOIN NGUOI_DUNG n ON n.ID = h.ID_NGUOI_NOP
                  LEFT JOIN NGUOI_DUNG cb ON cb.ID = h.ID_CAN_BO
                 WHERE h.ID = :id AND h.TRANG_THAI <> 'DRAFT'""", thamSo, (rs, i) -> new HoSoChiTiet(
                id, rs.getString("ma_ho_so"), rs.getString("trang_thai"), rs.getString("ma_thu_tuc"),
                rs.getString("ten_thu_tuc"), rs.getInt("so_ngay_xu_ly"), rs.getInt("phien_ban_bieu_mau"),
                rs.getString("bieu_mau_json"), rs.getString("giay_to_yeu_cau"), rs.getString("du_lieu_to_khai"),
                layThoiDiem(rs, "ngay_nop"), rs.getObject("han_giai_quyet", LocalDate.class),
                layThoiDiem(rs, "ngay_tao"), layThoiDiem(rs, "ngay_sua"), rs.getString("ho_ten_nguoi_nop"),
                rs.getString("so_cccd_nguoi_nop"), rs.getObject("id_can_bo", UUID.class),
                rs.getString("ten_can_bo_xu_ly"), rs.getString("ghi_chu_can_bo"), tepDinhKem, lichSu))
                .stream().findFirst()
                .orElseThrow(() -> ApiException.tao(HttpStatus.NOT_FOUND, "MSG-E010", "hồ sơ"));
    }

    public NoiDungTep taiTep(UUID id, UUID idTep) {
        ThongTinLuuTru tep = jdbc.query("""
                SELECT f.TEN_TEP, f.LOAI_TEP, f.KHOA_LUU_TRU
                  FROM TEP_HO_SO f JOIN HO_SO h ON h.ID = f.ID_HO_SO
                 WHERE f.ID = :idTep AND f.ID_HO_SO = :id AND h.TRANG_THAI <> 'DRAFT'""",
                Map.of("idTep", idTep, "id", id), (rs, i) -> new ThongTinLuuTru(rs.getString("ten_tep"),
                        rs.getString("loai_tep"), rs.getString("khoa_luu_tru")))
                .stream().findFirst()
                .orElseThrow(() -> ApiException.tao(HttpStatus.NOT_FOUND, "MSG-E010", "tệp đính kèm"));
        InputStream noiDung = luuTruS3Service.doc(tep.khoaLuuTru());
        log.info("document.downloaded applicationId={} documentId={} by={}", id, idTep, CurrentUser.layMaNguoiDung());
        return new NoiDungTep(tep.tenTep(), tep.loaiTep(), noiDung);
    }
}
