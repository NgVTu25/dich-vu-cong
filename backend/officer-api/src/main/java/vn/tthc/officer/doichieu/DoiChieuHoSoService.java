/*
 * So tờ khai đã nộp với dữ liệu dân cư, hộ gia đình mới nhất theo THU_TUC.ANH_XA_DIEN_SAN (DD-API-OFF-003).
 * Chỉ đọc, không lưu kết quả (QA-31). Không log giá trị.
 */
package vn.tthc.officer.doichieu;

import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import vn.tthc.officer.common.ApiException;
import vn.tthc.officer.doichieu.DoiChieuDtos.DoiChieuHoSo;
import vn.tthc.officer.doichieu.DoiChieuDtos.DoiTuongDoiChieu;
import vn.tthc.officer.doichieu.DoiChieuDtos.MucDoiChieu;
import vn.tthc.officer.doichieu.DoiChieuDtos.TongHopDoiChieu;

@Service
public class DoiChieuHoSoService {

    private static final Logger log = LoggerFactory.getLogger(DoiChieuHoSoService.class);

    private static final DateTimeFormatter NGAY_HIEN_THI = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private static final String SQL_DAN_CU = """
            SELECT r.*,
                   concat_ws(', ', nullif(DIA_CHI_THUONG_TRU, ''), nullif(TEN_XA_THUONG_TRU, ''),
                             nullif(TEN_TINH_THUONG_TRU, '')) AS DIA_CHI_THUONG_TRU_DAY_DU,
                   concat_ws(', ', nullif(DIA_CHI_HIEN_TAI, ''), nullif(TEN_XA_HIEN_TAI, ''),
                             nullif(TEN_TINH_HIEN_TAI, '')) AS DIA_CHI_HIEN_TAI_DAY_DU
              FROM CONG_DAN r
             WHERE SO_CCCD = :soCccd
            """;

    // Cùng cách chọn hộ với điền sẵn tờ khai (DD-API-CIT-010).
    private static final String SQL_HO_GIA_DINH = """
            SELECT h.LOAI_HO, h.MA_TINH, h.TEN_TINH, h.MA_XA, h.TEN_XA, h.DIA_CHI_CHI_TIET
              FROM THANH_VIEN_HO tv
              JOIN HO_GIA_DINH h ON h.ID = tv.ID_HO_GIA_DINH
             WHERE tv.SO_CCCD = :soCccd AND tv.DANG_CU_TRU AND h.TRANG_THAI = 'ACTIVE'
             ORDER BY tv.NGAY_VAO_HO DESC
            """;

    private final NamedParameterJdbcTemplate jdbc;
    private final ObjectMapper mapper;
    private final KiemTraThongTinCoBan kiemTraThongTinCoBan;

    public DoiChieuHoSoService(NamedParameterJdbcTemplate jdbc, ObjectMapper mapper,
                               KiemTraThongTinCoBan kiemTraThongTinCoBan) {
        this.jdbc = jdbc;
        this.mapper = mapper;
        this.kiemTraThongTinCoBan = kiemTraThongTinCoBan;
    }

    @Transactional(readOnly = true, timeout = 5)
    public DoiChieuHoSo doiChieu(UUID id) {
        List<String[]> hoSo = jdbc.query("""
                SELECT h.DU_LIEU_TO_KHAI, t.ANH_XA_DIEN_SAN
                  FROM HO_SO h
                  JOIN THU_TUC t ON t.ID = h.ID_THU_TUC
                 WHERE h.ID = :id AND h.TRANG_THAI <> 'DRAFT'""", Map.of("id", id),
                (rs, i) -> new String[] {rs.getString(1), rs.getString(2)});
        if (hoSo.isEmpty()) {
            throw ApiException.tao(HttpStatus.NOT_FOUND, "MSG-E010", "hồ sơ");
        }
        String anhXa = hoSo.get(0)[1];
        JsonNode toKhai = mapper.readTree(hoSo.get(0)[0]);

        List<DoiTuongDoiChieu> danhSachDoiTuong = new ArrayList<>();
        List<MucDoiChieu> mucDoiChieu = new ArrayList<>();
        LinkedHashSet<String> truongLech = new LinkedHashSet<>();
        if (anhXa != null) {
            for (JsonNode doiTuong : mapper.readTree(anhXa).path("subjects")) {
                if (doiTuong.has("arrayKey")) throw anhXaChuaHoTro("arrayKey");
                String maDoiTuong = doiTuong.path("name").asString();
                String soCccd = layGiaTri(toKhai, doiTuong.path("idKey").asString());
                Map<String, Object> danCu = soCccd.isEmpty() ? null
                        : jdbc.queryForList(SQL_DAN_CU, Map.of("soCccd", soCccd)).stream().findFirst().orElse(null);
                danhSachDoiTuong.add(new DoiTuongDoiChieu(maDoiTuong, doiTuong.path("label").asString(),
                        soCccd.isEmpty() ? null : soCccd, danCu != null));
                themMucDoiChieu(mucDoiChieu, doiTuong, toKhai, soCccd, danCu);
                if (doiTuong.path("self").asBoolean(false) && "CONG_DAN".equals(doiTuong.path("source").asString(""))) {
                    truongLech.addAll(kiemTraCoBan(doiTuong, toKhai));
                }
            }
        }
        TongHopDoiChieu tongHop = TongHopDoiChieu.tao(mucDoiChieu);
        log.info("application.verification id={} match={} mismatch={} empty={} notFound={}",
                id, tongHop.khop(), tongHop.lech(), tongHop.rong(), tongHop.khongCoDuLieu());
        return new DoiChieuHoSo(id, Instant.now(), anhXa != null, tongHop, danhSachDoiTuong, mucDoiChieu,
                truongLech.isEmpty(), List.copyOf(truongLech));
    }

    private void themMucDoiChieu(List<MucDoiChieu> mucDoiChieu, JsonNode doiTuong, JsonNode toKhai, String soCccd,
                                 Map<String, Object> danCu) {
        Map<String, Map<String, Object>> hoGiaDinh = new LinkedHashMap<>();
        if (danCu != null) {
            for (Map<String, Object> dong : jdbc.queryForList(SQL_HO_GIA_DINH, Map.of("soCccd", soCccd))) {
                hoGiaDinh.putIfAbsent((String) dong.get("LOAI_HO"), dong);
            }
        }
        for (JsonNode truong : doiTuong.path("fields")) {
            JsonNode dieuKien = truong.path("when");
            if (dieuKien.isObject()
                    && !dieuKien.path("eq").asString("").equals(layGiaTri(toKhai, dieuKien.path("key").asString()))) {
                continue;
            }
            String cot = truong.path("column").asString("");
            if (cot.isEmpty()) throw anhXaChuaHoTro(truong.path("type").asString(""));
            String khoa = truong.path("key").asString();
            String kieu = truong.path("type").asString("TEXT");
            String giaTriKhai = layGiaTri(toKhai, khoa);
            Map<String, Object> banGhi = null;
            if (danCu != null) {
                String nguon = truong.path("source").asString(doiTuong.path("source").asString("CONG_DAN"));
                banGhi = switch (nguon) {
                    // Trường liên hệ điền từ tài khoản vẫn đối chiếu với cột cùng tên trên dữ liệu dân cư.
                    case "CONG_DAN", "NGUOI_DUNG" -> danCu;
                    case "HO_GIA_DINH" -> {
                        String loaiHo = truong.path("householdType").asString("THUONG_TRU");
                        Map<String, Object> ho = hoGiaDinh.get(loaiHo);
                        if (ho != null) yield ho;
                        // Không có hộ đang hiệu lực thì lấy địa chỉ trên dữ liệu dân cư.
                        String hauTo = "TAM_TRU".equals(loaiHo) ? "_HIEN_TAI" : "_THUONG_TRU";
                        String cotDanCu = ("DIA_CHI_CHI_TIET".equals(cot) ? "DIA_CHI" : cot) + hauTo;
                        Map<String, Object> thayThe = new LinkedHashMap<>();
                        if (!danCu.containsKey(cotDanCu)) throw anhXaChuaHoTro(cot);
                        thayThe.put(cot, danCu.get(cotDanCu));
                        if (cot.startsWith("MA_")) thayThe.put("TEN_" + cot.substring(3), danCu.get("TEN_" + cot.substring(3) + hauTo));
                        yield thayThe;
                    }
                    default -> throw anhXaChuaHoTro(nguon);
                };
                if (!banGhi.containsKey(cot)) throw anhXaChuaHoTro(cot);
            }
            Object giaTri = banGhi == null ? null : banGhi.get(cot);
            String giaTriDanCu = giaTri == null ? "" : giaTri.toString();
            String hienThiKhai = hienThi(kieu, giaTriKhai);
            String hienThiDanCu = hienThi(kieu, giaTriDanCu);
            // Ô chọn Tỉnh/Xã chỉ lưu mã; kèm tên lấy từ dữ liệu dân cư.
            if (cot.startsWith("MA_") && giaTri != null && banGhi.get("TEN_" + cot.substring(3)) != null) {
                hienThiDanCu = giaTriDanCu + " – " + banGhi.get("TEN_" + cot.substring(3));
                if (giaTriDanCu.equals(giaTriKhai)) hienThiKhai = hienThiDanCu;
            }
            String ketQua = giaTriKhai.isEmpty() ? "EMPTY"
                    : GiaTriDanCu.laRong(giaTriDanCu) ? "NOT_FOUND"
                    : GiaTriDanCu.giongNhau(kieu, giaTriKhai, giaTriDanCu) ? "MATCH" : "MISMATCH";
            mucDoiChieu.add(new MucDoiChieu(doiTuong.path("name").asString(), khoa, truong.path("label").asString(), kieu,
                    hienThiKhai, hienThiDanCu, ketQua));
        }
    }

    /** Cùng điều kiện với bước chặn phê duyệt (F-OFF-005, QA-50): CCCD và họ tên. SĐT lệch chỉ hiện ở bảng đối chiếu. */
    private List<String> kiemTraCoBan(JsonNode doiTuong, JsonNode toKhai) {
        String khoaCccd = doiTuong.path("idKey").asString();
        String khoaHoTen = "";
        for (JsonNode truong : doiTuong.path("fields")) {
            if (khoaHoTen.isEmpty() && "HO_TEN".equals(truong.path("column").asString(""))) {
                khoaHoTen = truong.path("key").asString();
            }
        }
        // Kê khai theo danh sách thì người đứng tên là người đại diện.
        JsonNode danhSach = doiTuong.path("danhSach");
        if (danhSach.isObject() && "THEO_DANH_SACH".equals(layGiaTri(toKhai, "truongHop"))) {
            khoaCccd = danhSach.path("idKey").asString();
            khoaHoTen = danhSach.path("hoTenKey").asString();
        }
        String soCccd = layGiaTri(toKhai, khoaCccd);
        Map<String, Object> danCu = soCccd.isEmpty() ? null
                : jdbc.queryForList(SQL_DAN_CU, Map.of("soCccd", soCccd)).stream().findFirst().orElse(null);
        return kiemTraThongTinCoBan.kiemTra(soCccd, layGiaTri(toKhai, khoaHoTen), null,
                danCu == null ? null : (String) danCu.get("SO_CCCD"),
                danCu == null ? null : (String) danCu.get("HO_TEN"), null, false).truongLech();
    }

    private static String layGiaTri(JsonNode toKhai, String khoa) {
        return toKhai.path(khoa).asString("").trim();
    }

    private static String hienThi(String kieu, String giaTri) {
        if (giaTri.isEmpty()) return null;
        if (!"DATE".equals(kieu)) return giaTri;
        String ngay = GiaTriDanCu.chuanHoa(kieu, giaTri);
        if (!ngay.matches("\\d{4}-\\d{2}-\\d{2}")) return giaTri;
        try {
            return LocalDate.parse(ngay).format(NGAY_HIEN_THI);
        } catch (DateTimeParseException e) {
            return giaTri; // ngày không tồn tại, ví dụ 1990-02-30
        }
    }

    /** Ánh xạ có cấu hình mà code chưa so được: báo lỗi (500) thay vì lặng lẽ bỏ qua một mục đối chiếu. */
    private static IllegalStateException anhXaChuaHoTro(String chiTiet) {
        return new IllegalStateException("verification.mapping.invalid " + chiTiet);
    }
}
