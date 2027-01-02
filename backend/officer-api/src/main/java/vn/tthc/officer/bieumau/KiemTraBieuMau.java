/* Quy tắc kiểm tra biểu mẫu Form.io trước khi lưu (DD-API-OFF-018 CHK-02..CHK-09). */
package vn.tthc.officer.bieumau;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;

@Service
public class KiemTraBieuMau {

    private static final int DUNG_LUONG_TOI_DA = 512 * 1024;
    private static final Set<String> LOAI_DUOC_DUNG = Set.of("textfield", "textarea", "number", "datetime", "select",
            "selectboxes", "radio", "checkbox", "email", "datagrid", "panel", "columns", "htmlelement");
    private static final Set<String> LOAI_TRINH_BAY = Set.of("panel", "columns", "htmlelement");
    private static final Set<String> THUOC_TINH_MA_LENH = Set.of("custom", "customConditional", "calculateValue",
            "customDefaultValue", "logic", "disableFunction", "customOptions", "attributes", "conditionalAddButton",
            "module", "controller", "settings", "onChange", "onSetItems");
    // Form.io chạy chuỗi của các thuộc tính ngày như mã lệnh nếu không đọc được thành ngày.
    private static final Set<String> THUOC_TINH_NGAY = Set.of("defaultDate", "minDate", "maxDate");
    private static final Pattern NGAY_ISO = Pattern.compile("^\\d{4}-\\d{2}-\\d{2}(T[0-9:.+Z-]*)?$");
    // Danh sách cho phép: thuộc tính lạ của Form.io có thể là chỗ chạy mã mà danh sách cấm bỏ sót.
    private static final Set<String> THUOC_TINH_THANH_PHAN = Set.of(
            "addAnother", "addAnotherPosition", "addons", "allowCalculateOverride", "allowInput",
            "allowMultipleMasks", "applyMaskOn", "attributes", "attrs", "authenticate", "autoAdjust", "autoExpand",
            "autocomplete", "autofocus", "bordered", "breadcrumb", "calculateServer", "calculateValue", "case",
            "className", "clearOnHide", "clearOnRefresh", "code", "collapsed", "collapsible", "columns",
            "components", "condensed", "conditional", "conditionalAddButton", "content", "currency", "custom",
            "customClass", "customConditional", "customDefaultValue", "customMessage", "customOptions", "data",
            "dataGridLabel", "dataSrc", "dataType", "datePicker", "datepickerMode", "dbIndex", "decimalLimit",
            "defaultDate", "defaultOpen", "defaultValue", "delimiter", "description", "disableAddingRemovingRows",
            "disableLimit", "disabled", "displayInTimezone", "displayMask", "editor", "enableDate",
            "enableMaxDateInput", "enableMinDateInput", "enableRowGroups", "enableTime", "encrypted", "eq",
            "errorLabel", "errors", "fieldSet", "fileTypes", "filter", "fixedSize", "format", "fuseOptions",
            "hidden", "hideLabel", "hideOnChildrenHidden", "hover", "id", "idPath", "ignoreCache", "indexeddb",
            "initEmpty", "inline", "input", "inputFormat", "inputMask", "inputType", "isNew", "key", "kickbox",
            "label", "labelMargin", "labelPosition", "labelWidth", "layoutFixed", "lazyLoad", "limit", "lockKey",
            "logic", "mask", "maxSelectedCountMessage", "maxSizeKb", "minSearch", "minSelectedCountMessage",
            "modalEdit", "multiple", "name", "note", "optionsLabelPosition", "overlay", "persistent", "placeholder",
            "prefix", "properties", "protected", "readOnlyValue", "redrawOn", "refreshOn", "refreshOnBlur",
            "refreshOnChange", "reorder", "requireDecimal", "required", "rowClass", "rows", "searchDebounce",
            "searchEnabled", "searchField", "searchThreshold", "selectFields", "selectThreshold", "selectValues",
            "serverOverride", "shortcut", "shortcutButtons", "show", "showCharCount", "showWordCount", "size",
            "spellcheck", "striped", "suffix", "tabindex", "tableView", "tag", "tags", "template", "theme",
            "thousandsSeparator", "timePicker", "timezone", "title", "tooltip", "tree", "truncateMultipleSpaces",
            "type", "unique", "uniqueOptions", "useExactSearch", "useLocaleSettings", "validate", "validateOn",
            "validateWhenHidden", "value", "valueProperty", "values", "when", "widget", "width", "wysiwyg");
    private static final Set<String> THE_HTML = Set.of("p", "div", "span", "label", "strong", "h3", "h4", "h5", "h6");
    private static final Pattern DINH_DANG_KHOA = Pattern.compile("^[A-Za-z][A-Za-z0-9_]{0,49}$");
    private static final Pattern MAU_DU_LIEU = Pattern.compile("\\{\\{\\s*(data|item)(\\.[A-Za-z][A-Za-z0-9_]*)+\\s*}}");
    private static final String NGUON_URL = "https://provinces.open-api.vn/api/v2/";
    // Danh mục tỉnh, xã qua máy chủ web (V31); biểu mẫu cũ còn gọi thẳng NGUON_URL.
    private static final Pattern NGUON_TINH_THANH = Pattern.compile("^/tinh-thanh(/\\{\\{ data\\.[A-Za-z][A-Za-z0-9_]* }})?$");

    /** Trả danh sách lý do không hợp lệ theo thứ tự gặp; rỗng là hợp lệ. */
    public List<String> kiemTra(JsonNode bieuMau) {
        if (!bieuMau.isObject() || !dungCauTruc(bieuMau.path("components")) || coKyTuNul(bieuMau)) {
            return List.of("sai cấu trúc");
        }
        if (bieuMau.toString().getBytes(StandardCharsets.UTF_8).length > DUNG_LUONG_TOI_DA) {
            return List.of("lớn hơn 512 KB");
        }
        Set<String> lyDo = new LinkedHashSet<>();
        for (Map.Entry<String, JsonNode> muc : bieuMau.properties()) {
            boolean hopLe = muc.getKey().equals("components") || muc.getKey().equals("title")
                    || muc.getKey().equals("display") && muc.getValue().asString("").equals("form");
            if (!hopLe) lyDo.add("thuộc tính " + muc.getKey() + " của biểu mẫu không được hỗ trợ");
        }
        if (!coTruongNhap(bieuMau.path("components"))) lyDo.add("chưa có trường nhập nào");
        duyet(bieuMau.path("components"), new HashSet<>(), lyDo);
        timMaLenh(bieuMau, null, lyDo);
        return new ArrayList<>(lyDo);
    }

    /** Khóa của các trường nhập nằm ngoài mọi bảng (datagrid), dùng khi kích hoạt (DD-API-OFF-019 CHK-03). */
    public Set<String> layKhoaNgoaiBang(JsonNode bieuMau) {
        Set<String> khoa = new HashSet<>();
        duyet(bieuMau.path("components"), khoa, new HashSet<>());
        return khoa;
    }

    private static boolean dungCauTruc(JsonNode thanhPhan) {
        if (!thanhPhan.isArray()) return false;
        for (JsonNode tp : thanhPhan) {
            if (!tp.isObject() || !tp.path("type").isString() || !tp.path("key").isString()) return false;
            String loai = tp.path("type").asString();
            if ((loai.equals("panel") || loai.equals("datagrid")) && !dungCauTruc(tp.path("components"))) return false;
            if (loai.equals("columns")) {
                if (!tp.path("columns").isArray()) return false;
                for (JsonNode cot : tp.path("columns")) {
                    if (!dungCauTruc(cot.path("components"))) return false;
                }
            }
        }
        return true;
    }

    /** PostgreSQL không lưu được U+0000 trong JSONB. */
    private static boolean coKyTuNul(JsonNode nut) {
        if (nut.isString()) return nut.asString().indexOf('\0') >= 0;
        for (Map.Entry<String, JsonNode> muc : nut.properties()) {
            if (muc.getKey().indexOf('\0') >= 0) return true;
        }
        for (JsonNode con : nut.values()) {
            if (coKyTuNul(con)) return true;
        }
        return false;
    }

    private static boolean coTruongNhap(JsonNode thanhPhan) {
        for (JsonNode tp : thanhPhan) {
            String loai = tp.path("type").asString();
            if (!LOAI_TRINH_BAY.contains(loai)) return true;
            if (loai.equals("panel") && coTruongNhap(tp.path("components"))) return true;
            for (JsonNode cot : tp.path("columns")) {
                if (coTruongNhap(cot.path("components"))) return true;
            }
        }
        return false;
    }

    /** phamVi giữ khóa đã gặp ngoài bảng hoặc trong cùng một bảng (CHK-06). */
    private void duyet(JsonNode thanhPhan, Set<String> phamVi, Set<String> lyDo) {
        for (JsonNode tp : thanhPhan) {
            String loai = tp.path("type").asString();
            String khoa = tp.path("key").asString();
            if (!LOAI_DUOC_DUNG.contains(loai)) lyDo.add("loại " + loai + " không được hỗ trợ");
            for (Map.Entry<String, JsonNode> muc : tp.properties()) {
                if (!THUOC_TINH_THANH_PHAN.contains(muc.getKey()) && !THUOC_TINH_MA_LENH.contains(muc.getKey())) {
                    lyDo.add(khoa + " dùng thuộc tính " + muc.getKey() + " không được hỗ trợ");
                }
            }
            if (loai.equals("datetime")) kiemTraNgay(tp.path("defaultValue"), khoa, lyDo);
            if (!DINH_DANG_KHOA.matcher(khoa).matches()) lyDo.add("khóa " + khoa + " sai định dạng");
            if (!LOAI_TRINH_BAY.contains(loai) && !phamVi.add(khoa)) lyDo.add("khóa " + khoa + " bị trùng");
            kiemTraNguonDanhSach(tp, khoa, lyDo);
            if (loai.equals("htmlelement")) kiemTraTheHtml(tp, khoa, lyDo);
            if (loai.equals("panel")) duyet(tp.path("components"), phamVi, lyDo);
            if (loai.equals("datagrid")) duyet(tp.path("components"), new HashSet<>(), lyDo);
            if (loai.equals("columns")) {
                for (JsonNode cot : tp.path("columns")) duyet(cot.path("components"), phamVi, lyDo);
            }
        }
    }

    private static void kiemTraNguonDanhSach(JsonNode tp, String khoa, Set<String> lyDo) {
        String nguon = tp.path("dataSrc").asString("");
        String url = tp.path("data").path("url").asString("");
        boolean hopLe = nguon.isEmpty() || nguon.equals("values")
                || nguon.equals("url") && (url.startsWith(NGUON_URL) || NGUON_TINH_THANH.matcher(url).matches());
        if (!hopLe) lyDo.add(khoa + " lấy danh sách từ nguồn không cho phép");
    }

    private static void kiemTraTheHtml(JsonNode tp, String khoa, Set<String> lyDo) {
        String the = tp.path("tag").asString("");
        boolean coThuocTinh = false;
        for (JsonNode thuocTinh : tp.path("attrs")) coThuocTinh |= !thuocTinh.path("attr").asString("").isEmpty();
        if (!the.isEmpty() && !THE_HTML.contains(the) || coThuocTinh) {
            lyDo.add(khoa + " dùng thẻ hoặc thuộc tính HTML không cho phép");
        }
    }

    /** CHK-07: xét mọi thuộc tính ở mọi cấp; lý do ghi khóa của thành phần gần nhất. */
    private static void timMaLenh(JsonNode nut, String khoa, Set<String> lyDo) {
        String lyDoMaLenh = (khoa == null ? "biểu mẫu" : khoa) + " có mã lệnh";
        if (nut.isString()) {
            String chuoi = nut.asString();
            // Form.io xóa "ctx." trước khi biên dịch mẫu, nên "{ctx.{" sẽ thành "{{".
            if (chuoi.contains("ctx.") || chuoi.contains("{%") || MAU_DU_LIEU.matcher(chuoi).replaceAll("").contains("{{")) lyDo.add(lyDoMaLenh);
            return;
        }
        for (Map.Entry<String, JsonNode> muc : nut.properties()) {
            if (THUOC_TINH_MA_LENH.contains(muc.getKey()) && coGiaTri(muc.getValue())) lyDo.add(lyDoMaLenh);
            if (THUOC_TINH_NGAY.contains(muc.getKey())) kiemTraNgay(muc.getValue(), khoa, lyDo);
            if (muc.getKey().equals("components") && muc.getValue().isArray()) {
                for (JsonNode con : muc.getValue()) timMaLenh(con, con.path("key").asString(khoa), lyDo);
            } else {
                timMaLenh(muc.getValue(), khoa, lyDo);
            }
        }
        if (nut.isArray()) {
            for (JsonNode con : nut) timMaLenh(con, khoa, lyDo);
        }
    }

    private static void kiemTraNgay(JsonNode giaTri, String khoa, Set<String> lyDo) {
        String ngay = giaTri.asString("");
        if (!ngay.isEmpty() && !NGAY_ISO.matcher(ngay).matches()) {
            lyDo.add((khoa == null ? "biểu mẫu" : khoa) + " có mã lệnh");
        }
    }

    private static boolean coGiaTri(JsonNode giaTri) {
        if (giaTri.isNull()) return false;
        if (giaTri.isBoolean()) return giaTri.booleanValue();
        if (giaTri.isString()) return !giaTri.asString().isEmpty();
        return !giaTri.isContainer() || !giaTri.isEmpty();
    }
}
