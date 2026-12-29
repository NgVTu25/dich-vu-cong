/* Đọc, lưu và kích hoạt phiên bản biểu mẫu (F-OFF-010..012, TBL-015). */
package vn.tthc.officer.bieumau;

import vn.tthc.officer.nhatky.NhatKyThaoTacService;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import vn.tthc.officer.nhatky.DongNhatKy;
import vn.tthc.officer.nhatky.ThaoTac;
import vn.tthc.officer.xacthuc.CurrentUser;
import vn.tthc.officer.common.ApiException;
import vn.tthc.officer.bieumau.BieuMauDtos.PhienBanChiTiet;
import vn.tthc.officer.bieumau.BieuMauDtos.PhienBanTomTat;
import vn.tthc.officer.bieumau.BieuMauDtos.ThuTucBieuMau;

@Service
public class BieuMauService {

    private static final Logger log = LoggerFactory.getLogger(BieuMauService.class);
    private static final int SO_LY_DO_TOI_DA = 10;

    private final NamedParameterJdbcTemplate jdbc;
    private final KiemTraBieuMau kiemTraBieuMau;
    private final ObjectMapper mapper;
    private final NhatKyThaoTacService nhatKy;

    public BieuMauService(NamedParameterJdbcTemplate jdbc, KiemTraBieuMau kiemTraBieuMau, ObjectMapper mapper,
                          NhatKyThaoTacService nhatKy) {
        this.nhatKy = nhatKy;
        this.jdbc = jdbc;
        this.kiemTraBieuMau = kiemTraBieuMau;
        this.mapper = mapper;
    }

    @Transactional(readOnly = true, timeout = 5)
    public List<ThuTucBieuMau> layDanhSach() {
        Map<String, ThuTucBieuMau> thuTuc = new LinkedHashMap<>();
        jdbc.query("""
                SELECT t.MA_THU_TUC, t.TEN_THU_TUC, b.PHIEN_BAN, b.TRANG_THAI, b.NGAY_TAO, n.HO_TEN AS TEN_NGUOI_TAO
                  FROM THU_TUC t
                  JOIN BIEU_MAU_THU_TUC b ON b.ID_THU_TUC = t.ID
                  LEFT JOIN NGUOI_DUNG n ON n.ID = b.NGUOI_TAO
                 WHERE t.DANG_AP_DUNG
                 ORDER BY t.MA_THU_TUC, b.PHIEN_BAN DESC""", rs -> {
            String ten = rs.getString("ten_thu_tuc");
            thuTuc.computeIfAbsent(rs.getString("ma_thu_tuc"), ma -> new ThuTucBieuMau(ma, ten, new ArrayList<>()))
                    .danhSachPhienBan().add(new PhienBanTomTat(rs.getInt("phien_ban"), rs.getString("trang_thai"),
                            rs.getString("ten_nguoi_tao"), rs.getObject("ngay_tao", java.time.OffsetDateTime.class).toInstant()));
        });
        return List.copyOf(thuTuc.values());
    }

    @Transactional(readOnly = true, timeout = 5)
    public PhienBanChiTiet layPhienBan(String maThuTuc, String phienBan) {
        int so = docPhienBan(phienBan);
        record Dong(Integer phienBan, String trangThai, String bieuMau) {}
        List<Dong> dong = jdbc.query("""
                SELECT b.PHIEN_BAN, b.TRANG_THAI, b.BIEU_MAU_JSON
                  FROM THU_TUC t
                  LEFT JOIN BIEU_MAU_THU_TUC b ON b.ID_THU_TUC = t.ID AND b.PHIEN_BAN = :phienBan
                 WHERE t.MA_THU_TUC = :maThuTuc AND t.DANG_AP_DUNG""", Map.of("maThuTuc", maThuTuc, "phienBan", so),
                (rs, i) -> new Dong(rs.getObject("phien_ban", Integer.class), rs.getString("trang_thai"),
                        rs.getString("bieu_mau_json")));
        if (dong.isEmpty()) throw khongThay("thủ tục");
        Dong d = dong.get(0);
        if (d.phienBan() == null) throw khongThay("phiên bản biểu mẫu");
        return new PhienBanChiTiet(d.phienBan(), d.trangThai(), d.bieuMau());
    }

    @Transactional(timeout = 5)
    public int luuPhienBan(String maThuTuc, JsonNode bieuMau) {
        if (bieuMau == null || bieuMau.isNull()) {
            throw ApiException.duLieuKhongHopLe(Map.of("bieuMau", "Vui lòng nhập biểu mẫu."));
        }
        UUID maNguoiDung = CurrentUser.layMaNguoiDung();
        List<String> lyDo = kiemTraBieuMau.kiemTra(bieuMau);
        if (!lyDo.isEmpty()) {
            log.info("form.rejected maThuTuc={} soLyDo={} by={}", maThuTuc, lyDo.size(), maNguoiDung);
            throw ApiException.tao(HttpStatus.BAD_REQUEST, "MSG-E028",
                    String.join("; ", lyDo.subList(0, Math.min(lyDo.size(), SO_LY_DO_TOI_DA))));
        }
        UUID idThuTuc = (UUID) khoaThuTuc(maThuTuc).get("id");
        UUID idPhienBan = UUID.randomUUID();
        Integer phienBan = jdbc.queryForObject("""
                INSERT INTO BIEU_MAU_THU_TUC (ID, ID_THU_TUC, PHIEN_BAN, TRANG_THAI, BIEU_MAU_JSON, NGUOI_TAO, NGUOI_SUA)
                SELECT :id, :idThuTuc,
                       GREATEST(max(PHIEN_BAN), (SELECT PHIEN_BAN_DA_XOA FROM THU_TUC WHERE ID = :idThuTuc)) + 1,
                       'DRAFT', :bieuMau::jsonb, :maNguoiDung, :maNguoiDung
                  FROM BIEU_MAU_THU_TUC
                 WHERE ID_THU_TUC = :idThuTuc
                RETURNING PHIEN_BAN""", Map.of("id", idPhienBan, "idThuTuc", idThuTuc,
                "bieuMau", bieuMau.toString(), "maNguoiDung", maNguoiDung), Integer.class);
        ghiNhatKy(ThaoTac.FORM_SAVE, maNguoiDung, idPhienBan, maThuTuc, phienBan);
        log.info("form.saved maThuTuc={} phienBan={} by={}", maThuTuc, phienBan, maNguoiDung);
        return phienBan;
    }

    @Transactional(timeout = 5)
    public void kichHoat(String maThuTuc, String phienBan) {
        int so = docPhienBan(phienBan);
        Map<String, Object> thuTuc = khoaThuTuc(maThuTuc);
        UUID maNguoiDung = CurrentUser.layMaNguoiDung();
        Map<String, Object> thamSo = Map.of("idThuTuc", thuTuc.get("id"), "phienBan", so, "maNguoiDung", maNguoiDung);
        List<Map<String, Object>> dong = jdbc.queryForList("""
                SELECT ID, TRANG_THAI, BIEU_MAU_JSON::text AS BIEU_MAU
                  FROM BIEU_MAU_THU_TUC
                 WHERE ID_THU_TUC = :idThuTuc AND PHIEN_BAN = :phienBan""", thamSo);
        if (dong.isEmpty()) throw khongThay("phiên bản biểu mẫu");
        if ("ACTIVE".equals(dong.get(0).get("trang_thai"))) return;
        kiemTraTruongAnhXa((String) thuTuc.get("anh_xa"), (String) dong.get(0).get("bieu_mau"));

        // Lưu trữ bản cũ trước: chỉ mục duy nhất chỉ cho một dòng ACTIVE mỗi thủ tục.
        jdbc.update("""
                UPDATE BIEU_MAU_THU_TUC SET TRANG_THAI = 'ARCHIVED', NGAY_SUA = now(), NGUOI_SUA = :maNguoiDung
                 WHERE ID_THU_TUC = :idThuTuc AND TRANG_THAI = 'ACTIVE'""", thamSo);
        jdbc.update("""
                UPDATE BIEU_MAU_THU_TUC SET TRANG_THAI = 'ACTIVE', NGAY_SUA = now(), NGUOI_SUA = :maNguoiDung
                 WHERE ID_THU_TUC = :idThuTuc AND PHIEN_BAN = :phienBan""", thamSo);
        jdbc.update("""
                UPDATE THU_TUC t
                   SET BIEU_MAU_JSON = b.BIEU_MAU_JSON, PHIEN_BAN = b.PHIEN_BAN, NGAY_SUA = now(), NGUOI_SUA = :maNguoiDung
                  FROM BIEU_MAU_THU_TUC b
                 WHERE t.ID = :idThuTuc AND b.ID_THU_TUC = t.ID AND b.PHIEN_BAN = :phienBan""", thamSo);
        ghiNhatKy(ThaoTac.FORM_ACTIVATE, maNguoiDung, (UUID) dong.get(0).get("id"), maThuTuc, so);
        log.info("form.activated maThuTuc={} tu={} den={} by={}", maThuTuc, thuTuc.get("phien_ban"), so, maNguoiDung);
    }

    /** Chỉ xóa bản nháp: bản đang áp dụng và lưu trữ còn được hồ sơ đọc theo. */
    @Transactional(timeout = 5)
    public void xoaBanNhap(String maThuTuc, String phienBan) {
        int so = docPhienBan(phienBan);
        Map<String, Object> thamSo = Map.of("idThuTuc", khoaThuTuc(maThuTuc).get("id"), "phienBan", so);
        List<Map<String, Object>> dong = jdbc.queryForList("""
                SELECT ID, TRANG_THAI
                  FROM BIEU_MAU_THU_TUC
                 WHERE ID_THU_TUC = :idThuTuc AND PHIEN_BAN = :phienBan""", thamSo);
        if (dong.isEmpty()) throw khongThay("phiên bản biểu mẫu");
        if (!"DRAFT".equals(dong.get(0).get("trang_thai"))) throw ApiException.tao(HttpStatus.CONFLICT, "MSG-E032");
        UUID maNguoiDung = CurrentUser.layMaNguoiDung();
        jdbc.update("DELETE FROM BIEU_MAU_THU_TUC WHERE ID_THU_TUC = :idThuTuc AND PHIEN_BAN = :phienBan", thamSo);
        // Số đã xóa không được cấp lại: người đang mở danh sách cũ sẽ không kích hoạt hay xóa nhầm bản khác.
        jdbc.update("UPDATE THU_TUC SET PHIEN_BAN_DA_XOA = GREATEST(PHIEN_BAN_DA_XOA, :phienBan) WHERE ID = :idThuTuc", thamSo);
        ghiNhatKy(ThaoTac.FORM_DELETE, maNguoiDung, (UUID) dong.get(0).get("id"), maThuTuc, so);
        log.info("form.deleted maThuTuc={} phienBan={} by={}", maThuTuc, so, maNguoiDung);
    }

    private void ghiNhatKy(ThaoTac thaoTac, UUID maNguoiDung, UUID idPhienBan, String maThuTuc, int phienBan) {
        nhatKy.ghiNgay(List.of(DongNhatKy.veBieuMau(thaoTac, maNguoiDung, idPhienBan, maThuTuc + " v" + phienBan)));
    }

    /** Khóa dòng THU_TUC trước mọi câu ghi, để các thao tác trên cùng thủ tục chạy lần lượt. */
    private Map<String, Object> khoaThuTuc(String maThuTuc) {
        List<Map<String, Object>> dong = jdbc.queryForList("""
                SELECT ID, PHIEN_BAN, ANH_XA_DIEN_SAN::text AS ANH_XA
                  FROM THU_TUC
                 WHERE MA_THU_TUC = :maThuTuc AND DANG_AP_DUNG
                   FOR NO KEY UPDATE""", Map.of("maThuTuc", maThuTuc));
        if (dong.isEmpty()) throw khongThay("thủ tục");
        return dong.get(0);
    }

    /** Cán bộ đối chiếu các trường này ở cấp ngoài cùng của tờ khai, thiếu thì không phê duyệt được (QA-61). */
    private void kiemTraTruongAnhXa(String anhXa, String bieuMau) {
        if (anhXa == null) return;
        Map<String, String> canCo = new LinkedHashMap<>();
        for (JsonNode chuThe : mapper.readTree(anhXa).path("subjects")) {
            themKhoa(canCo, chuThe.path("idKey").asString(""), "");
            themKhoa(canCo, chuThe.path("prefillWhen").path("key").asString(""), "");
            for (JsonNode truong : chuThe.path("fields")) {
                themKhoa(canCo, truong.path("key").asString(""), truong.path("label").asString(""));
            }
        }
        Set<String> daCo = kiemTraBieuMau.layKhoaNgoaiBang(mapper.readTree(bieuMau));
        List<String> thieu = canCo.entrySet().stream().filter(k -> !daCo.contains(k.getKey()))
                .map(k -> k.getValue().isEmpty() ? k.getKey() : k.getValue() + " (" + k.getKey() + ")").toList();
        if (!thieu.isEmpty()) throw ApiException.tao(HttpStatus.BAD_REQUEST, "MSG-E029", String.join(", ", thieu));
    }

    private static void themKhoa(Map<String, String> canCo, String khoa, String nhan) {
        if (!khoa.isEmpty() && canCo.getOrDefault(khoa, "").isEmpty()) canCo.put(khoa, nhan);
    }

    private static int docPhienBan(String phienBan) {
        try {
            return Integer.parseInt(phienBan);
        } catch (NumberFormatException e) {
            throw khongThay("phiên bản biểu mẫu");
        }
    }

    private static ApiException khongThay(String doiTuong) {
        return ApiException.tao(HttpStatus.NOT_FOUND, "MSG-E010", doiTuong);
    }
}
