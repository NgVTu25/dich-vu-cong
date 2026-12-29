/*
 * Kiểm tra tờ khai theo luật khai báo trong biểu mẫu Form.io của đúng phiên bản (F-CIT-004, F-CIT-006):
 * bắt buộc, độ dài, pattern, email, ẩn/hiện theo điều kiện và từng dòng của bảng. Trình duyệt đã kiểm tra,
 * nhưng API có thể bị gọi thẳng.
 * Luật giữa các ô ngày không khai được trong biểu mẫu nên đặt ở đây theo khóa ô.
 * shortcut: quản trị đổi khóa ô thì luật ngày không còn áp dụng; chuyển luật vào biểu mẫu khi khóa hay đổi.
 * shortcut: chỉ đối chiếu danh sách lựa chọn khai sẵn trong biểu mẫu, không gọi danh sách lấy từ URL; lưu danh mục vào CSDL khi cần.
 * shortcut: chưa kiểm tra min/max số; làm khi biểu mẫu cần.
 */
package vn.tthc.citizen.hoso;

import org.springframework.context.MessageSource;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;
import tools.jackson.databind.node.StringNode;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

@Service
public class KiemTraToKhai {

    private static final Locale VI = Locale.forLanguageTag("vi");
    private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");

    private static final Pattern SO = Pattern.compile("^-?\\d+(\\.\\d+)?$");

    private static final ZoneId MUI_GIO_VN = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final Set<String> KHONG_SAU_HOM_NAY =
            Set.of("ngaySinh", "ngaySinhDaiDien", "ngayCapGplx", "ngayTrungTuyen", "ngayKetLuan");
    // Dòng lưu ý trên biểu mẫu TAM_TRU: thời hạn tạm trú tối đa 2 năm.
    private static final Set<String> HAN_TAM_TRU = Set.of("thoiHanTamTruDenNgay", "thoiHanTamTruDs", "thoiHanDeNghi");
    private static final int SO_NAM_TAM_TRU_TOI_DA = 2;
    // Trần cho ô không khai maxLength. Ô một dòng phải chứa được địa chỉ điền sẵn: 255 + xã 100 + tỉnh 100 và dấu phẩy.
    private static final int DO_DAI_O_MOT_DONG = 500;
    private static final int DO_DAI_O_NHIEU_DONG = 5000;
    private static final Set<String> TOAN_TU = Set.of("isEqual", "isNotEqual", "isEmpty", "isNotEmpty");

    private final ObjectMapper mapper;
    private final MessageSource messages;
    private final Clock clock;

    public KiemTraToKhai(ObjectMapper mapper, MessageSource messages, Clock clock) {
        this.mapper = mapper;
        this.messages = messages;
        this.clock = clock;
    }

    /** Trả lỗi theo khóa "duLieuToKhai.<key>"; rỗng là hợp lệ. */
    public Map<String, String> kiemTra(String bieuMau, String duLieuToKhai) {
        JsonNode duLieu = mapper.readTree(duLieuToKhai);
        JsonNode thanhPhan = mapper.readTree(bieuMau).path("components");
        // Ô điều khiển ẩn/hiện chưa được gửi thì lấy giá trị mặc định như Form.io, để không bỏ qua cả khối.
        Set<String> oDieuKhien = new HashSet<>();
        ObjectNode goc = gocDieuKien(thanhPhan, duLieu, oDieuKhien);
        Map<String, String> loi = new LinkedHashMap<>();
        duyet(thanhPhan, duLieu, goc, "duLieuToKhai.", loi);
        // Giá trị bịa ở ô điều khiển sẽ ẩn cả khối, nên phải thuộc danh sách lựa chọn.
        kiemTraLuaChon(thanhPhan, duLieu, oDieuKhien, loi);
        return loi;
    }

    /** Dữ liệu dùng để xét điều kiện ẩn/hiện: giá trị gửi lên, thiếu thì lấy mặc định của biểu mẫu. */
    private ObjectNode gocDieuKien(JsonNode thanhPhan, JsonNode duLieu, Set<String> oDieuKhien) {
        ObjectNode goc = mapper.createObjectNode();
        docBieuMau(thanhPhan, goc, oDieuKhien);
        duLieu.properties().forEach(muc -> goc.set(muc.getKey(), muc.getValue()));
        return goc;
    }

    /**
     * Người dân không sửa được ô khóa nên server tự ghi giá trị mặc định, bỏ qua giá trị API gửi lên. Ô đang ẩn theo điều kiện thì
     * xóa, để hồ sơ không mang giá trị không áp dụng (ví dụ lệ phí của hồ sơ miễn phí).
     * shortcut: ô khóa không khai defaultValue giữ nguyên vì có thể do server điền sẵn; xét thêm khi biểu mẫu dùng tới.
     */
    public String ghiMacDinhOKhoa(String bieuMau, String duLieuToKhai) {
        JsonNode thanhPhan = mapper.readTree(bieuMau).path("components");
        ObjectNode duLieu = (ObjectNode) mapper.readTree(duLieuToKhai);
        ghiOKhoa(thanhPhan, duLieu, gocDieuKien(thanhPhan, duLieu, new HashSet<>()), false, false);
        return duLieu.toString();
    }

    private static void ghiOKhoa(JsonNode nut, ObjectNode dong, ObjectNode goc, boolean khoaTuKhoiCha, boolean anTuKhoiCha) {
        if (nut.isArray()) {
            nut.forEach(con -> ghiOKhoa(con, dong, goc, khoaTuKhoiCha, anTuKhoiCha));
            return;
        }
        if (!nut.isObject()) return;
        boolean khoa = khoaTuKhoiCha || nut.path("disabled").asBoolean(false);
        // Điều kiện dùng toán tử chưa hỗ trợ thì không biết ô có ẩn hay không: ghi mặc định, không xóa.
        boolean an = anTuKhoiCha || hieuDuocDieuKien(nut) && !dangHien(nut, dong, goc);
        String ten = nut.path("key").asString("");
        JsonNode macDinh = nut.path("defaultValue");
        if (khoa && coMacDinh(macDinh) && nut.has("type") && !ten.isEmpty()) {
            if (an) dong.remove(ten);
            else dong.set(ten, macDinh);
        }
        if (nut.path("type").asString("").equals("datagrid")) {
            for (JsonNode cacO : dong.path(ten)) {
                if (cacO instanceof ObjectNode o) ghiOKhoa(nut.path("components"), o, goc, khoa, an);
            }
            return;
        }
        ghiOKhoa(nut.path("components"), dong, goc, khoa, an);
        for (JsonNode cot : nut.path("columns")) ghiOKhoa(cot.path("components"), dong, goc, khoa, an);
    }

    /** Bảng rỗng hoặc chỉ có dòng trống là chỗ giữ chỗ của trình thiết kế, không phải giá trị mặc định. */
    private static boolean coMacDinh(JsonNode macDinh) {
        if (macDinh.isMissingNode() || macDinh.isNull()) return false;
        if (macDinh.isString()) return !macDinh.asString().isEmpty();
        return !macDinh.isArray() || macDinh.valueStream().anyMatch(dong -> !dong.isObject() || !dong.isEmpty());
    }

    private static boolean hieuDuocDieuKien(JsonNode tp) {
        return tp.path("conditional").path("conditions").valueStream()
                .allMatch(d -> TOAN_TU.contains(d.path("operator").asString("")));
    }

    private static void docBieuMau(JsonNode nut, ObjectNode macDinh, Set<String> oDieuKhien) {
        if (nut.isObject() && nut.path("type").asString("").equals("datagrid")) return;
        if (nut.isObject()) {
            if (nut.has("type") && nut.has("defaultValue")) macDinh.set(nut.path("key").asString(""), nut.path("defaultValue"));
            JsonNode dieuKien = nut.path("conditional");
            oDieuKhien.add(dieuKien.path("when").asString(""));
            dieuKien.path("conditions").forEach(d -> oDieuKhien.add(d.path("component").asString("")));
        }
        for (JsonNode con : nut.values()) docBieuMau(con, macDinh, oDieuKhien);
    }

    /** Ô điều khiển bị ẩn hoặc khóa không qua {@link #duyet} nhưng vẫn quyết định ô khác, nên phải đối chiếu riêng. */
    private void kiemTraLuaChon(JsonNode nut, JsonNode duLieu, Set<String> oDieuKhien, Map<String, String> loi) {
        if (nut.isObject() && nut.path("type").asString("").equals("datagrid")) return;
        if (nut.isObject() && oDieuKhien.contains(nut.path("key").asString(""))) {
            String khoa = nut.path("key").asString("");
            JsonNode giaTri = duLieu.path(khoa);
            if (!giaTri.isContainer() && !giaTri.asString("").isEmpty() && !thuocDanhSach(danhSachCoDinh(nut), giaTri)) {
                loi.putIfAbsent("duLieuToKhai." + khoa, thongBao("MSG-E002", nhan(nut)));
            }
        }
        for (JsonNode con : nut.values()) kiemTraLuaChon(con, duLieu, oDieuKhien, loi);
    }

    /** Danh sách lựa chọn khai sẵn trong biểu mẫu; rỗng khi ô không phải ô chọn hoặc danh sách lấy từ URL. */
    private static JsonNode danhSachCoDinh(JsonNode tp) {
        String loai = tp.path("type").asString("");
        if (!tp.path("dataSrc").asString("values").equals("values")) return tp.path("khongCo");
        if (loai.equals("radio")) return tp.path("values");
        return loai.equals("select") ? tp.path("data").path("values") : tp.path("khongCo");
    }

    private static boolean thuocDanhSach(JsonNode danhSach, JsonNode giaTri) {
        return danhSach.isEmpty() || danhSach.valueStream().anyMatch(muc -> khopLuaChon(muc.path("value").asString(""), giaTri));
    }

    /** Form.io đổi lựa chọn "TRUE" thành true và "01" thành 1, nên không so nguyên chuỗi với hai kiểu này. */
    private static boolean khopLuaChon(String luaChon, JsonNode giaTri) {
        if (giaTri.isBoolean()) return luaChon.equalsIgnoreCase(giaTri.asString());
        if (giaTri.isNumber() && SO.matcher(luaChon).matches()) return new BigDecimal(luaChon).compareTo(giaTri.decimalValue()) == 0;
        return luaChon.equals(giaTri.asString(""));
    }

    /** Ô đánh dấu chỉ nhận true/false; nhóm ô đánh dấu chỉ nhận các khóa khai trong biểu mẫu. */
    private static boolean dungKieuDanhDau(JsonNode tp, JsonNode giaTri) {
        if (giaTri.isMissingNode() || giaTri.isNull() || giaTri.isString() && giaTri.asString().isEmpty()) return true;
        if (!tp.path("type").asString("").equals("selectboxes")) return giaTri.isBoolean();
        return giaTri.isObject() && giaTri.properties().stream()
                .allMatch(muc -> muc.getValue().isBoolean() && thuocDanhSach(tp.path("values"), StringNode.valueOf(muc.getKey())));
    }

    private void duyet(JsonNode thanhPhan, JsonNode dong, JsonNode goc, String tienTo, Map<String, String> loi) {
        for (JsonNode tp : thanhPhan) {
            // Ô ẩn hoặc bị khóa sẵn trong biểu mẫu thì người dân không điền được.
            if (tp.path("hidden").asBoolean(false) || tp.path("disabled").asBoolean(false) || !dangHien(tp, dong, goc)) continue;
            String loai = tp.path("type").asString("");
            if (loai.equals("panel")) {
                duyet(tp.path("components"), dong, goc, tienTo, loi);
            } else if (loai.equals("columns")) {
                for (JsonNode cot : tp.path("columns")) duyet(cot.path("components"), dong, goc, tienTo, loi);
            } else if (loai.equals("datagrid")) {
                kiemTraBang(tp, dong, goc, tienTo, loi);
            } else if (tp.path("input").asBoolean(true) && !loai.equals("htmlelement") && !loai.equals("button")) {
                kiemTraTruong(tp, dong, tienTo, loi);
            }
        }
    }

    private void kiemTraBang(JsonNode tp, JsonNode dong, JsonNode goc, String tienTo, Map<String, String> loi) {
        String khoa = tp.path("key").asString("");
        JsonNode cacDong = dong.path(khoa);
        if (!cacDong.isMissingNode() && !cacDong.isNull() && !cacDong.isArray()) {
            loi.put(tienTo + khoa, thongBao("MSG-E002", nhan(tp)));
        } else if (!cacDong.isEmpty()) {
            for (int i = 0; i < cacDong.size(); i++) {
                duyet(tp.path("components"), cacDong.get(i), goc, tienTo + khoa + "[" + i + "].", loi);
            }
        } else if (tp.path("validate").path("required").asBoolean(false)) {
            loi.put(tienTo + khoa, thongBao("MSG-E001", nhan(tp)));
        } else if (!tp.path("initEmpty").asBoolean(false)) {
            // Form.io luôn giữ một dòng nếu bảng không bật initEmpty.
            duyet(tp.path("components"), mapper.createObjectNode(), goc, tienTo + khoa + "[0].", loi);
        }
    }

    private void kiemTraTruong(JsonNode tp, JsonNode dong, String tienTo, Map<String, String> loi) {
        String ten = tp.path("key").asString("");
        String khoa = tienTo + ten;
        JsonNode giaTri = dong.path(ten);
        JsonNode luat = tp.path("validate");
        String loai = tp.path("type").asString("");
        if ((loai.equals("checkbox") || loai.equals("selectboxes")) && !dungKieuDanhDau(tp, giaTri)) {
            loi.put(khoa, thongBao("MSG-E002", nhan(tp)));
            return;
        }
        if (trong(loai, giaTri)) {
            if (luat.path("required").asBoolean(false)) {
                loi.put(khoa, thongBao(loai.equals("select") || loai.equals("radio") ? "MSG-E008" : "MSG-E001", nhan(tp)));
            }
            return;
        }
        if (loai.equals("checkbox") || loai.equals("selectboxes")) return;
        Iterable<JsonNode> cacGiaTri = tp.path("multiple").asBoolean(false) && giaTri.isArray() ? giaTri.values() : List.of(giaTri);
        JsonNode danhSach = danhSachCoDinh(tp);
        for (JsonNode muc : cacGiaTri) {
            if (loai.equals("datetime")) {
                kiemTraNgay(tp, dong, muc, khoa, loi);
            } else if (muc.isString() || muc.isNumber() || muc.isBoolean() && !danhSach.isEmpty()) {
                // Số gửi thay chuỗi vẫn phải qua mẫu và độ dài.
                boolean saiSo = loai.equals("number") && !muc.isNumber() && !SO.matcher(muc.asString()).matches();
                if (!saiSo && thuocDanhSach(danhSach, muc)) kiemTraChuoi(tp, muc.asString(), khoa, loi);
                else loi.put(khoa, thongBao("MSG-E002", nhan(tp)));
            } else {
                loi.put(khoa, thongBao("MSG-E002", nhan(tp)));
            }
        }
    }

    private void kiemTraChuoi(JsonNode tp, String chuoi, String khoa, Map<String, String> loi) {
        JsonNode luat = tp.path("validate");
        String loai = tp.path("type").asString("");
        int toiDa = luat.path("maxLength").asInt(0);
        if (toiDa <= 0) toiDa = loai.equals("textarea") ? DO_DAI_O_NHIEU_DONG : DO_DAI_O_MOT_DONG;
        if (chuoi.length() > toiDa) {
            loi.put(khoa, thongBao("MSG-E007", nhan(tp), String.valueOf(toiDa)));
        } else if (chuoi.length() < luat.path("minLength").asInt(0) || !khopMau(luat.path("pattern").asString(""), chuoi)
                || loai.equals("email") && !EMAIL.matcher(chuoi).matches()) {
            loi.put(khoa, thongBao("MSG-E002", nhan(tp)));
        }
    }

    private void kiemTraNgay(JsonNode tp, JsonNode dong, JsonNode giaTri, String khoa, Map<String, String> loi) {
        String ten = tp.path("key").asString("");
        LocalDate ngay = docNgay(giaTri);
        LocalDate homNay = LocalDate.ofInstant(clock.instant(), MUI_GIO_VN);
        if (ngay == null) {
            loi.put(khoa, thongBao("MSG-E002", nhan(tp)));
        } else if (KHONG_SAU_HOM_NAY.contains(ten) && ngay.isAfter(homNay)) {
            loi.put(khoa, thongBao("MSG-E033", nhan(tp)));
        } else if (HAN_TAM_TRU.contains(ten)
                && (!ngay.isAfter(homNay) || ngay.isAfter(homNay.plusYears(SO_NAM_TAM_TRU_TOI_DA)))) {
            loi.put(khoa, thongBao("MSG-E034", nhan(tp), String.valueOf(SO_NAM_TAM_TRU_TOI_DA)));
        } else if (ten.equals("tamVangDenNgay") && truoc(ngay, docNgay(dong.path("tamVangTuNgay")))) {
            loi.put(khoa, thongBao("MSG-E035", nhan(tp)));
        } else if (ten.equals("ngayHetHanGplx")) {
            LocalDate ngayCap = docNgay(dong.path("ngayCapGplx"));
            if (ngayCap != null && !ngay.isAfter(ngayCap)) loi.put(khoa, thongBao("MSG-E036", nhan(tp)));
        }
    }

    private static boolean truoc(LocalDate ngay, LocalDate moc) { return moc != null && ngay.isBefore(moc); }

    /** Form.io gửi "yyyy-MM-dd" hoặc ISO có múi giờ; không đọc được thì trả null. */
    private static LocalDate docNgay(JsonNode giaTri) {
        if (!giaTri.isString()) return null;
        String chuoi = giaTri.asString();
        try {
            return chuoi.length() == 10 ? LocalDate.parse(chuoi)
                    : OffsetDateTime.parse(chuoi).atZoneSameInstant(MUI_GIO_VN).toLocalDate();
        } catch (DateTimeException e) {
            return null;
        }
    }

    private static boolean trong(String loai, JsonNode giaTri) {
        if (giaTri.isMissingNode() || giaTri.isNull()) return true;
        if (loai.equals("checkbox")) return !giaTri.asBoolean(false);
        if (loai.equals("selectboxes")) return giaTri.valueStream().noneMatch(muc -> muc.asBoolean(false));
        if (giaTri.isString()) return giaTri.asString().isBlank();
        return giaTri.isContainer() && giaTri.isEmpty();
    }

    private static boolean khopMau(String mau, String chuoi) {
        if (mau.isEmpty()) return true;
        try {
            return Pattern.compile(mau).matcher(chuoi).matches();
        } catch (PatternSyntaxException e) {
            return true; // Mẫu do quản trị nhập sai thì không chặn người dân.
        }
    }

    /** Hai dạng điều kiện của Form.io: {show, when, eq} và {show, conjunction, conditions}. */
    private static boolean dangHien(JsonNode tp, JsonNode dong, JsonNode goc) {
        JsonNode dieuKien = tp.path("conditional");
        boolean hienKhiKhop = dieuKien.path("show").asString("").equals("true");
        if (dieuKien.path("show").asString("").isEmpty()) return true;
        JsonNode danhSach = dieuKien.path("conditions");
        if (danhSach.isArray() && !danhSach.isEmpty()) {
            // shortcut: toán tử chưa hỗ trợ thì không kiểm tra ô đó (tránh chặn nhầm); thêm khi biểu mẫu dùng tới.
            if (!danhSach.valueStream().allMatch(d -> TOAN_TU.contains(d.path("operator").asString("")))) return false;
            boolean motTrong = dieuKien.path("conjunction").asString("all").equals("any");
            boolean khop = motTrong
                    ? danhSach.valueStream().anyMatch(d -> khopDieuKien(d, dong, goc))
                    : danhSach.valueStream().allMatch(d -> khopDieuKien(d, dong, goc));
            return khop == hienKhiKhop;
        }
        String khoa = dieuKien.path("when").asString("");
        if (khoa.isEmpty()) return true;
        return bang(layGiaTri(khoa, dong, goc), dieuKien.path("eq").asString("")) == hienKhiKhop;
    }

    private static boolean khopDieuKien(JsonNode dieuKien, JsonNode dong, JsonNode goc) {
        JsonNode giaTri = layGiaTri(dieuKien.path("component").asString(""), dong, goc);
        String canSo = dieuKien.path("value").asString("");
        return switch (dieuKien.path("operator").asString("")) {
            case "isEqual" -> bang(giaTri, canSo);
            case "isNotEqual" -> !bang(giaTri, canSo);
            case "isEmpty" -> trong("", giaTri);
            case "isNotEmpty" -> !trong("", giaTri);
            default -> false;
        };
    }

    /** Khóa có thể là "bang.cot": trong dòng của bảng thì lấy ô cùng dòng, nếu không thì lấy ở gốc. */
    private static JsonNode layGiaTri(String khoa, JsonNode dong, JsonNode goc) {
        String cuoi = khoa.substring(khoa.lastIndexOf('.') + 1);
        return dong.has(cuoi) ? dong.path(cuoi) : goc.path(cuoi);
    }

    /** Giống Form.io: ô chọn nhiều khớp khi có chứa giá trị. */
    private static boolean bang(JsonNode giaTri, String canSo) {
        if (giaTri.isArray()) return giaTri.valueStream().anyMatch(muc -> muc.asString("").equals(canSo));
        if (giaTri.isObject()) return giaTri.path(canSo).asBoolean(false);
        return giaTri.asString("").equals(canSo);
    }

    private static String nhan(JsonNode tp) {
        String nhan = tp.path("label").asString("");
        return nhan.isBlank() ? tp.path("key").asString("") : nhan;
    }

    private String thongBao(String ma, Object... thamSo) { return messages.getMessage(ma, thamSo, VI); }
}
