/* Quy tắc kiểm tra biểu mẫu, không cần CSDL (UT-196..UT-202). */
package vn.tthc.officer.bieumau;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

class KiemTraBieuMauTest {

    private final KiemTraBieuMau kiemTra = new KiemTraBieuMau();
    private final ObjectMapper json = new ObjectMapper();

    private List<String> loi(String bieuMau) { return kiemTra.kiemTra(json.readTree(bieuMau)); }

    /** Biểu mẫu gồm các thành phần cho trước; dấu nháy đơn thay cho nháy kép. */
    private List<String> loiCua(String... thanhPhan) {
        return loi(("{'components':[" + String.join(",", thanhPhan) + "]}").replace('\'', '"'));
    }

    private static String o(String khoa, String them) { return "{'type':'textfield','key':'" + khoa + "'" + them + "}"; }

    private static String khung(String loai, String khoa, String... con) {
        return "{'type':'" + loai + "','key':'" + khoa + "','components':[" + String.join(",", con) + "]}";
    }

    @Test
    void UT_196_structureAndSize() {
        for (String sai : new String[] {"[]", "{}", "{\"components\":{}}", "{\"components\":[{\"type\":\"textfield\"}]}",
                "{\"components\":[{\"type\":\"panel\",\"key\":\"a\"}]}",
                "{\"components\":[{\"type\":\"textfield\",\"key\":\"a\",\"label\":\"\\u0000\"}]}"}) {
            assertThat(loi(sai)).containsExactly("sai cấu trúc");
        }
        int khung = loiCuaKichThuoc(0);
        assertThat(loi(bieuMauDai(512 * 1024 - khung))).isEmpty();
        assertThat(loi(bieuMauDai(512 * 1024 - khung + 1))).containsExactly("lớn hơn 512 KB");
    }

    private String bieuMauDai(int soKyTu) {
        return "{\"components\":[{\"type\":\"textfield\",\"key\":\"a\",\"label\":\"" + "x".repeat(soKyTu) + "\"}]}";
    }

    private int loiCuaKichThuoc(int soKyTu) { return json.readTree(bieuMauDai(soKyTu)).toString().length(); }

    @Test
    void UT_197_noInputAndUnsupportedType() {
        assertThat(loiCua(khung("panel", "p"))).containsExactly("chưa có trường nhập nào");
        assertThat(loiCua("{'type':'file','key':'a'}", "{'type':'button','key':'b'}", "{'type':'form','key':'c'}"))
                .containsExactly("loại file không được hỗ trợ", "loại button không được hỗ trợ",
                        "loại form không được hỗ trợ");
    }

    @Test
    void UT_198_keyFormat() {
        for (String khoa : new String[] {"hoTen", "ho_ten", "a".repeat(50)}) assertThat(loiCua(o(khoa, ""))).isEmpty();
        for (String khoa : new String[] {"a".repeat(51), "1a", "a.b", "họTên", ""}) {
            assertThat(loiCua(o(khoa, ""))).containsExactly("khóa " + khoa + " sai định dạng");
        }
    }

    @Test
    void UT_199_duplicateKeyByScope() {
        String trung = "khóa hoTen bị trùng";
        assertThat(loiCua(khung("panel", "p1", o("hoTen", "")), khung("panel", "p2", o("hoTen", "")))).containsExactly(trung);
        assertThat(loiCua(o("hoTen", ""), khung("datagrid", "bang", o("hoTen", "")))).isEmpty();
        assertThat(loiCua(khung("datagrid", "bang", o("hoTen", ""), o("hoTen", "")))).containsExactly(trung);
        assertThat(loiCua("{'type':'columns','key':'c','columns':[{'components':[" + o("hoTen", "") + "]},{'components':["
                + o("hoTen", "") + "]}]}")).containsExactly(trung);
    }

    @Test
    void UT_200_noScripts() {
        String maLenh = "a có mã lệnh";
        for (String them : new String[] {",'custom':'x'", ",'customConditional':'x'", ",'calculateValue':'x'",
                ",'customDefaultValue':'x'", ",'logic':[1]", ",'disableFunction':true", ",'customOptions':{'a':1}",
                ",'validate':{'custom':'x'}", ",'label':'{% x %}'", ",'label':'{{ alert(1) }}'",
                ",'label':'{{ data.x }}{{ y() }}'"}) {
            assertThat(loiCua(o("a", them))).as(them).containsExactly(maLenh);
        }
        assertThat(loiCua(o("a", ",'custom':'','logic':[],'customOptions':{},'calculateValue':null,'disableFunction':false,"
                + "'label':'{{ data.x }}','description':'{{ item.name }}'"))).isEmpty();
    }

    @Test
    void UT_201_listSource() {
        for (String them : new String[] {",'dataSrc':'values'",
                ",'dataSrc':'url','data':{'url':'https://provinces.open-api.vn/api/v2/w/'}",
                ",'dataSrc':'url','data':{'url':'/tinh-thanh'}",
                ",'dataSrc':'url','data':{'url':'/tinh-thanh/{{ data.tinhTamTru }}'}"}) {
            assertThat(loiCua(o("a", them))).isEmpty();
        }
        for (String them : new String[] {",'dataSrc':'url','data':{'url':'https://example.com/'}",
                ",'dataSrc':'url','data':{'url':'https://provinces.open-api.vn.x.vn/'}", ",'dataSrc':'custom'",
                ",'dataSrc':'url','data':{'url':'/tinh-thanh-khac'}", ",'dataSrc':'url','data':{'url':'/tinh-thanh/../api/ho-so'}",
                ",'dataSrc':'url','data':{'url':'//tinh-thanh'}", ",'dataSrc':'url','data':{'url':'https://x.vn/tinh-thanh'}",
                ",'dataSrc':'url'",
                ",'dataSrc':'resource'"}) {
            assertThat(loiCua(o("a", them))).containsExactly("a lấy danh sách từ nguồn không cho phép");
        }
    }

    @Test
    void UT_202_htmlElement() {
        String nhap = o("a", "");
        String html = "{'type':'htmlelement','key':'h',";
        assertThat(loiCua(nhap, html + "'tag':'p','attrs':[{'attr':'','value':''}]}")).isEmpty();
        for (String them : new String[] {"'tag':'script'}", "'tag':'iframe'}", "'attrs':[{'attr':'onclick','value':'x'}]}"}) {
            assertThat(loiCua(nhap, html + them)).containsExactly("h dùng thẻ hoặc thuộc tính HTML không cho phép");
        }
    }

    /** Các đường Form.io chạy mã mà danh sách cấm cũ bỏ sót. */
    @Test
    void UT_200_noScriptsThroughOtherProperties() {
        for (String them : new String[] {",'onChange':'alert(1)'", ",'module':'alert(1)'", ",'onSetItems':'alert(1)'",
                ",'attributes':{'onfocus':'alert(1)'}", ",'conditionalAddButton':'show = 1'", ",'thuocTinhLa':1",
                ",'tooltip':'{ctx.{ alert(1) }}'", ",'defaultDate':'alert(1)'",
                ",'datePicker':{'maxDate':'alert(1)'}", ",'widget':{'type':'calendar','minDate':'alert(1)'}"}) {
            assertThat(loiCua(o("a", them))).as(them).isNotEmpty();
        }
        assertThat(loiCua("{'type':'datetime','key':'a','defaultValue':'alert(1)'}")).containsExactly("a có mã lệnh");
        assertThat(loiCua("{'type':'datetime','key':'a','defaultValue':'2026-12-28T00:00:00+07:00',"
                + "'datePicker':{'minDate':'2026-01-01','maxDate':null}}")).isEmpty();
        for (String goc : new String[] {"'module':'alert(1)'", "'controller':'alert(1)'", "'display':'wizard'",
                "'settings':{'sanitizeConfig':{'addAttr':['onerror']}}"}) {
            assertThat(loi(("{" + goc + ",'components':[" + o("a", "") + "]}").replace('\'', '"'))).as(goc).isNotEmpty();
        }
    }
}
