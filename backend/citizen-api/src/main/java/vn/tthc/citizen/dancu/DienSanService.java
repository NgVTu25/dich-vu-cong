/*
 * Điền sẵn và khóa trường tờ khai từ dữ liệu dân cư, hộ gia đình và tài khoản (F-CIT-009, DD-API-CIT-010).
 * Backend luôn ghi đè trường bị khóa khi tạo/lưu/nộp vì request có thể không đi qua giao diện. Không log giá trị.
 */
package vn.tthc.citizen.dancu;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.context.MessageSource;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;
import vn.tthc.citizen.thutuc.ThuTuc;
import vn.tthc.citizen.thutuc.ThuTucRepository;
import vn.tthc.citizen.xacthuc.CurrentUser;
import vn.tthc.citizen.common.ApiException;

@Service
public class DienSanService {

    private static final String SQL_TAI_KHOAN =
            "SELECT SO_CCCD, HO_TEN, SO_DIEN_THOAI, EMAIL FROM NGUOI_DUNG WHERE ID = :id";

    private static final String SQL_DAN_CU = """
            SELECT r.*,
                   concat_ws(', ', nullif(DIA_CHI_THUONG_TRU, ''), nullif(TEN_XA_THUONG_TRU, ''),
                             nullif(TEN_TINH_THUONG_TRU, '')) AS DIA_CHI_THUONG_TRU_DAY_DU,
                   concat_ws(', ', nullif(DIA_CHI_HIEN_TAI, ''), nullif(TEN_XA_HIEN_TAI, ''),
                             nullif(TEN_TINH_HIEN_TAI, '')) AS DIA_CHI_HIEN_TAI_DAY_DU
              FROM CONG_DAN r
             WHERE SO_CCCD = :soCccd
            """;

    private static final String SQL_HO_GIA_DINH = """
            SELECT h.LOAI_HO, h.MA_TINH, h.MA_XA, h.DIA_CHI_CHI_TIET
              FROM THANH_VIEN_HO tv
              JOIN HO_GIA_DINH h ON h.ID = tv.ID_HO_GIA_DINH
             WHERE tv.SO_CCCD = :soCccd AND tv.DANG_CU_TRU AND h.TRANG_THAI = 'ACTIVE'
             ORDER BY tv.NGAY_VAO_HO DESC
            """;

    public record DieuKien(String khoa, String bang) {}

    public record TruongDienSan(String khoa, Object giaTri, boolean khoaSua, DieuKien dienKhi, DieuKien dieuKien) {}

    public record KetQuaDienSan(boolean coDuLieu, List<TruongDienSan> truong) {}

    private final ThuTucRepository thuTucRepository;
    private final NamedParameterJdbcTemplate jdbc;
    private final ObjectMapper mapper;
    private final MessageSource messages;

    public DienSanService(ThuTucRepository thuTucRepository, NamedParameterJdbcTemplate jdbc,
                          ObjectMapper mapper, MessageSource messages) {
        this.thuTucRepository = thuTucRepository;
        this.jdbc = jdbc;
        this.mapper = mapper;
        this.messages = messages;
    }

    @Transactional(readOnly = true, timeout = 5)
    public KetQuaDienSan layDienSan(String maThuTuc) {
        if (maThuTuc == null || maThuTuc.isBlank()) {
            throw ApiException.duLieuKhongHopLe(Map.of("maThuTuc",
                    messages.getMessage("MSG-E008", new Object[] {"thủ tục"}, Locale.forLanguageTag("vi"))));
        }
        ThuTuc thuTuc = thuTucRepository.findByMaThuTucAndDangApDungTrue(maThuTuc.trim())
                .orElseThrow(() -> ApiException.tao(HttpStatus.NOT_FOUND, "MSG-E010", "thủ tục"));
        List<TruongDienSan> truong = layTruong(thuTuc, CurrentUser.layMaNguoiDung());
        return new KetQuaDienSan(!truong.isEmpty(), truong);
    }

    /**
     * Ghi đè trường bị khóa. Trường cho sửa (lock = false) chỉ điền khi tạo mới và request không gửi trường đó,
     * để không ghi đè lên ô người dân đã sửa hoặc xóa trống.
     */
    public String khoaTruong(ThuTuc thuTuc, String duLieuToKhai, UUID idNguoiDung, boolean taoMoi) {
        List<TruongDienSan> danhSachTruong = layTruong(thuTuc, idNguoiDung);
        if (danhSachTruong.isEmpty()) return duLieuToKhai;
        ObjectNode duLieu = (ObjectNode) mapper.readTree(duLieuToKhai);
        for (TruongDienSan truong : danhSachTruong) {
            if (!thoaDieuKien(truong.dienKhi(), duLieu) || !thoaDieuKien(truong.dieuKien(), duLieu)) continue;
            if (truong.khoaSua() || taoMoi && !duLieu.has(truong.khoa())) duLieu.set(truong.khoa(), mapper.valueToTree(truong.giaTri()));
        }
        return duLieu.toString();
    }

    private List<TruongDienSan> layTruong(ThuTuc thuTuc, UUID idNguoiDung) {
        if (thuTuc.getAnhXaDienSan() == null) return List.of();
        Map<String, Object> taiKhoan = layMotDong(SQL_TAI_KHOAN, Map.of("id", idNguoiDung));
        Object soCccd = taiKhoan.get("SO_CCCD");
        if (soCccd == null) return List.of();
        Map<String, Object> danCu = layMotDong(SQL_DAN_CU, Map.of("soCccd", soCccd));
        Map<String, Map<String, Object>> hoGiaDinh = new LinkedHashMap<>();
        for (Map<String, Object> dong : jdbc.queryForList(SQL_HO_GIA_DINH, Map.of("soCccd", soCccd))) {
            hoGiaDinh.putIfAbsent((String) dong.get("LOAI_HO"), dong);
        }

        List<TruongDienSan> ketQua = new ArrayList<>();
        for (JsonNode doiTuong : mapper.readTree(thuTuc.getAnhXaDienSan()).path("subjects")) {
            if (!doiTuong.path("self").asBoolean(false) || doiTuong.has("arrayKey")) continue;
            for (JsonNode truong : doiTuong.path("fields")) {
                String cot = truong.path("column").asString("");
                if (cot.isEmpty()) continue; // Trường chỉ dùng để đối chiếu.
                String nguon = truong.path("source").asString(doiTuong.path("source").asString("CONG_DAN"));
                Object giaTri = switch (nguon) {
                    case "CONG_DAN" -> danCu.get(cot);
                    case "NGUOI_DUNG" -> taiKhoan.get(cot);
                    case "HO_GIA_DINH" -> layTuHo(hoGiaDinh, danCu, truong.path("householdType").asString("THUONG_TRU"), cot);
                    default -> null;
                };
                if (giaTri == null || giaTri.toString().isBlank()) continue;
                if ("DATE".equals(truong.path("type").asString(""))) giaTri = giaTri + "T00:00:00+07:00";
                ketQua.add(new TruongDienSan(truong.path("key").asString(), giaTri, truong.path("lock").asBoolean(true),
                        docDieuKien(doiTuong.path("prefillWhen")), docDieuKien(truong.path("when"))));
            }
        }
        return ketQua;
    }

    /** Không có hộ đang hiệu lực thì lấy địa chỉ trên dữ liệu dân cư. */
    private static Object layTuHo(Map<String, Map<String, Object>> hoGiaDinh, Map<String, Object> danCu,
                                  String loaiHo, String cot) {
        Map<String, Object> ho = hoGiaDinh.get(loaiHo);
        if (ho != null) return ho.get(cot);
        String hauTo = "TAM_TRU".equals(loaiHo) ? "_HIEN_TAI" : "_THUONG_TRU";
        return danCu.get(("DIA_CHI_CHI_TIET".equals(cot) ? "DIA_CHI" : cot) + hauTo);
    }

    private Map<String, Object> layMotDong(String sql, Map<String, Object> thamSo) {
        List<Map<String, Object>> dong = jdbc.queryForList(sql, thamSo);
        return dong.isEmpty() ? Map.of() : dong.get(0);
    }

    private static DieuKien docDieuKien(JsonNode nut) {
        return nut.isObject() ? new DieuKien(nut.path("key").asString(), nut.path("eq").asString()) : null;
    }

    private static boolean thoaDieuKien(DieuKien dieuKien, ObjectNode duLieu) {
        return dieuKien == null || dieuKien.bang().equals(duLieu.path(dieuKien.khoa()).asString("").trim());
    }
}
