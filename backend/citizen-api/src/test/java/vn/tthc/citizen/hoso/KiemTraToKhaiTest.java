/* Kiểm thử bộ kiểm tra tờ khai theo biểu mẫu (DD-API-CIT-007). */
package vn.tthc.citizen.hoso;

import org.junit.jupiter.api.Test;
import org.springframework.context.support.ResourceBundleMessageSource;
import tools.jackson.databind.json.JsonMapper;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class KiemTraToKhaiTest {

    // "Hôm nay" là 29/12/2026 theo giờ Việt Nam.
    private final KiemTraToKhai kiemTra = new KiemTraToKhai(JsonMapper.builder().build(), thongBao(),
            Clock.fixed(Instant.parse("2026-12-29T03:00:00Z"), ZoneOffset.UTC));

    private static ResourceBundleMessageSource thongBao() {
        var nguon = new ResourceBundleMessageSource();
        nguon.setBasename("messages");
        nguon.setDefaultEncoding("UTF-8");
        return nguon;
    }

    private Map<String, String> loi(String thanhPhan, String duLieu) {
        return kiemTra.kiemTra("{\"components\":[" + thanhPhan.replace('\'', '"') + "]}", duLieu.replace('\'', '"'));
    }

    private static final String HO_TEN = "{'type':'textfield','key':'hoTen','label':'Họ tên','input':true,'validate':{'required':true}}";

    @Test
    void truongBatBuocThieuHoacChiCoKhoangTrang() {
        assertThat(loi(HO_TEN, "{}")).containsEntry("duLieuToKhai.hoTen", "Vui lòng nhập Họ tên.");
        assertThat(loi(HO_TEN, "{'hoTen':'  '}")).containsKey("duLieuToKhai.hoTen");
        assertThat(loi(HO_TEN, "{'hoTen':'An'}")).isEmpty();
    }

    @Test
    void oDanhDauVaOSoKhongNhanRac() {
        String nhom = "{'type':'selectboxes','key':'nhan','values':[{'value':'a'},{'value':'b'}]}";
        for (String rac : new String[]{"{'bia':true}", "'abc'", "{'a':'x'}", "['a']"}) {
            assertThat(loi(nhom, "{'nhan':" + rac + "}")).as(rac).containsKey("duLieuToKhai.nhan");
        }
        assertThat(loi(nhom, "{'nhan':{'a':true,'b':false}}")).isEmpty();
        assertThat(loi("{'type':'checkbox','key':'o'}", "{'o':'abc'}")).containsKey("duLieuToKhai.o");
        assertThat(loi("{'type':'number','key':'n'}", "{'n':'abc'}")).containsKey("duLieuToKhai.n");
        assertThat(loi("{'type':'number','key':'n'}", "{'n':12.5}")).isEmpty();
    }

    @Test
    void luaChonHopLeKhongBiBaoSai() {
        String chon = "{'type':'select','key':'c','data':{'values':[{'value':'TRUE'},{'value':'01'}]}}";
        assertThat(loi(chon, "{'c':true}")).isEmpty();
        assertThat(loi(chon, "{'c':1}")).isEmpty();
        assertThat(loi(chon, "{'c':2}")).containsKey("duLieuToKhai.c");
        String nhieu = "{'type':'select','key':'c','multiple':true,'data':{'values':[{'value':'A'},{'value':'B'}]}}";
        assertThat(loi(nhieu, "{'c':['A','B']}")).isEmpty();
        String radioUrl = "{'type':'radio','key':'t','dataSrc':'url','values':[{'label':'','value':''}]}";
        assertThat(loi(radioUrl, "{'t':1}")).isEmpty();
    }

    private String ghiKhoa(String thanhPhan, String duLieu) {
        return kiemTra.ghiMacDinhOKhoa("{\"components\":[" + thanhPhan.replace('\'', '"') + "]}", duLieu.replace('\'', '"'))
                .replace('"', '\'');
    }

    @Test
    void oKhoaLuonLayGiaTriMacDinh() {
        String o = "{'type':'number','key':'phi','defaultValue':7000,'disabled':true}";
        for (String gui : new String[]{"{'phi':0}", "{'phi':null}", "{'phi':''}", "{'phi':{'a':1}}", "{}"}) {
            assertThat(ghiKhoa(o, gui)).as(gui).isEqualTo("{'phi':7000}");
        }
        String an = "{'type':'number','key':'phi','defaultValue':7000,'disabled':true,"
                + "'conditional':{'show':true,'when':'co','eq':'x'}}";
        assertThat(ghiKhoa(an, "{'co':'y','phi':0}")).isEqualTo("{'co':'y'}");
        assertThat(ghiKhoa(an, "{'co':'x'}")).isEqualTo("{'co':'x','phi':7000}");
        String con = "{'type':'number','key':'phi','defaultValue':7000}";
        String khoi = "{'type':'panel','key':'p','disabled':true,'components':[{'type':'columns','key':'c','columns':[{'components':["
                + con + "]}]}]}";
        assertThat(ghiKhoa(khoi, "{'phi':0}")).isEqualTo("{'phi':7000}");
        String bang = "{'type':'datagrid','key':'ds','disabled':true,'components':[" + con + "]}";
        assertThat(ghiKhoa(bang, "{'ds':[{'phi':0},{}]}")).isEqualTo("{'ds':[{'phi':7000},{'phi':7000}]}");
        assertThat(ghiKhoa("{'type':'textfield','key':'ten','disabled':true,'defaultValue':''}", "{'ten':'An'}"))
                .isEqualTo("{'ten':'An'}");
        assertThat(ghiKhoa(con, "{'phi':0}")).isEqualTo("{'phi':0}");
        String toanTuLa = "{'type':'number','key':'phi','defaultValue':7000,'disabled':true,'conditional':{'show':true,"
                + "'conditions':[{'component':'tuoi','operator':'greaterThan','value':18}]}}";
        assertThat(ghiKhoa(toanTuLa, "{'tuoi':20,'phi':0}")).isEqualTo("{'tuoi':20,'phi':7000}");
        String bangKhoa = "{'type':'datagrid','key':'ds','disabled':true,'defaultValue':[{'ten':'A'}],"
                + "'components':[{'type':'textfield','key':'ten'}]}";
        assertThat(ghiKhoa(bangKhoa, "{'ds':[{'ten':'bia'},{'ten':'X'}]}")).isEqualTo("{'ds':[{'ten':'A'}]}");
        String bangTrong = bangKhoa.replace("[{'ten':'A'}]", "[{}]");
        assertThat(ghiKhoa(bangTrong, "{'ds':[{'ten':'X'}]}")).isEqualTo("{'ds':[{'ten':'X'}]}");
    }

    @Test
    void tranDoDaiTheoLoaiO() {
        for (String loai : new String[]{"textfield", "email", "phoneNumber"}) {
            String o = "{'type':'" + loai + "','key':'o'}";
            assertThat(loi(o, "{'o':'" + "a".repeat(501) + "'}")).as(loai).containsKey("duLieuToKhai.o");
        }
        String motDong = "{'type':'textfield','key':'o'}";
        // Địa chỉ điền sẵn dài nhất: 255 + ", " + xã 100 + ", " + tỉnh 100.
        assertThat(loi(motDong, "{'o':'" + "a".repeat(459) + "'}")).isEmpty();
        String nhieuDong = "{'type':'textarea','key':'o'}";
        assertThat(loi(nhieuDong, "{'o':'" + "a".repeat(5000) + "'}")).isEmpty();
        assertThat(loi(nhieuDong, "{'o':'" + "a".repeat(5001) + "'}")).containsKey("duLieuToKhai.o");
        String tuKhai = "{'type':'textfield','key':'o','validate':{'maxLength':300}}";
        assertThat(loi(tuKhai, "{'o':'" + "a".repeat(300) + "'}")).isEmpty();
        assertThat(loi(tuKhai, "{'o':'" + "a".repeat(301) + "'}")).containsKey("duLieuToKhai.o");
    }

    @Test
    void duyetTrongPanelVaColumns() {
        String form = "{'type':'panel','key':'p','components':[{'type':'columns','key':'c','columns':[{'components':[" + HO_TEN + "]}]}]}";
        assertThat(loi(form, "{}")).containsKey("duLieuToKhai.hoTen");
    }

    @Test
    void luaChonVaODanhDauBatBuoc() {
        String form = "{'type':'checkbox','key':'camKet','validate':{'required':true}},"
                + "{'type':'selectboxes','key':'nhan','validate':{'required':true}}";
        assertThat(loi(form, "{'camKet':false,'nhan':{'email':false}}")).containsOnlyKeys("duLieuToKhai.camKet", "duLieuToKhai.nhan");
        assertThat(loi(form, "{'camKet':true,'nhan':{'email':true}}")).isEmpty();
    }

    @Test
    void dinhDangVaDoDai() {
        String form = "{'type':'textfield','key':'so','validate':{'pattern':'[0-9]{12}'}},"
                + "{'type':'email','key':'email'},"
                + "{'type':'textfield','key':'ma','validate':{'maxLength':3}}";
        assertThat(loi(form, "{'so':'12a','email':'sai','ma':'abcd'}"))
                .containsOnlyKeys("duLieuToKhai.so", "duLieuToKhai.email", "duLieuToKhai.ma");
        assertThat(loi(form, "{'so':'001090000001','email':'a@b.vn','ma':'abc'}")).isEmpty();
        assertThat(loi(form, "{}")).isEmpty();
    }

    @Test
    void oDangAnThiBoQua() {
        String form = "{'type':'radio','key':'hinhThuc'},"
                + "{'type':'panel','key':'p','conditional':{'show':true,'when':'hinhThuc','eq':'khaiHo'},'components':[" + HO_TEN + "]},"
                + "{'type':'textfield','key':'an','hidden':true,'validate':{'required':true}},"
                + "{'type':'textfield','key':'khoa','disabled':true,'validate':{'required':true}},"
                + "{'type':'textfield','key':'moi','validate':{'required':true},'conditional':{'show':true,'conjunction':'all',"
                + "'conditions':[{'component':'hinhThuc','operator':'isEqual','value':'khac'}]}}";
        assertThat(loi(form, "{'hinhThuc':'chinhChu'}")).isEmpty();
        assertThat(loi(form, "{'hinhThuc':'khaiHo'}")).containsOnlyKeys("duLieuToKhai.hoTen");
        assertThat(loi(form, "{'hinhThuc':'khac'}")).containsOnlyKeys("duLieuToKhai.moi");
    }

    @Test
    void oDieuKhienDungMacDinhVaPhaiThuocDanhSach() {
        String form = "{'type':'select','key':'truongHop','defaultValue':'A','data':{'values':[{'value':'A'},{'value':'B'}]}},"
                + "{'type':'panel','key':'p','conditional':{'show':true,'when':'truongHop','eq':'A'},'components':[" + HO_TEN + "]}";
        assertThat(loi(form, "{}")).containsOnlyKeys("duLieuToKhai.hoTen");
        assertThat(loi(form, "{'truongHop':'bia'}")).containsOnlyKeys("duLieuToKhai.truongHop");
        assertThat(loi(form, "{'truongHop':'B'}")).isEmpty();
    }

    @Test
    void saiKieuDuLieuKhongLachDuoc() {
        String dieuKhien = "{'type':'select','key':'truongHop','data':{'values':[{'value':'A'}]}},"
                + "{'type':'panel','key':'p','conditional':{'show':true,'when':'truongHop','eq':'A'},'components':[" + HO_TEN + "]}";
        for (String giaTri : new String[]{"1", "true", "['A']", "{'x':1}"}) {
            assertThat(loi(dieuKhien, "{'truongHop':" + giaTri + "}")).containsKey("duLieuToKhai.truongHop");
        }
        String soDinhDanh = "{'type':'textfield','key':'so','validate':{'pattern':'[0-9]{12}'}}";
        assertThat(loi(soDinhDanh, "{'so':1}")).containsKey("duLieuToKhai.so");
        assertThat(loi(soDinhDanh, "{'so':{'x':1}}")).containsKey("duLieuToKhai.so");
        String radio = "{'type':'radio','key':'doiTuongKhai','values':[{'value':'CHINH_CHU'}]}";
        assertThat(loi(radio, "{'doiTuongKhai':'BIA'}")).containsKey("duLieuToKhai.doiTuongKhai");
        String bang = "{'type':'datagrid','key':'ds','initEmpty':true,'components':[" + HO_TEN + "]}";
        assertThat(loi(bang, "{'ds':'abc'}")).containsKey("duLieuToKhai.ds");
        assertThat(loi(ngay("ngaySinh"), "{'ngaySinh':'+999999999-12-31T23:59:59-18:00'}")).containsKey("duLieuToKhai.ngaySinh");
        String nhieuNgay = "{'type':'datetime','key':'ngayNghi','multiple':true}";
        assertThat(loi(nhieuNgay, "{'ngayNghi':['2027-01-01','2027-01-02']}")).isEmpty();
        String toanTuLa = "{'type':'textfield','key':'b','validate':{'required':true},'conditional':{'show':false,"
                + "'conditions':[{'component':'tuoi','operator':'greaterThan','value':18}]}}";
        assertThat(loi(toanTuLa, "{'tuoi':20}")).isEmpty();
    }

    private static String ngay(String khoa) {
        return "{'type':'datetime','key':'" + khoa + "','label':'" + khoa + "'}";
    }

    @Test
    void khoangTuDenPhaiDungThuTu() {
        String form = ngay("tamVangTuNgay") + "," + ngay("tamVangDenNgay");
        assertThat(loi(form, "{'tamVangTuNgay':'2027-01-10T00:00:00+07:00','tamVangDenNgay':'2027-01-09T00:00:00+07:00'}"))
                .containsOnlyKeys("duLieuToKhai.tamVangDenNgay");
        assertThat(loi(form, "{'tamVangTuNgay':'2027-01-10','tamVangDenNgay':'2027-01-10'}")).isEmpty();
        String gplx = ngay("ngayCapGplx") + "," + ngay("ngayHetHanGplx");
        assertThat(loi(gplx, "{'ngayCapGplx':'2020-01-01','ngayHetHanGplx':'2020-01-01'}"))
                .containsOnlyKeys("duLieuToKhai.ngayHetHanGplx");
    }

    @Test
    void ngayKhongDuocOTuongLai() {
        assertThat(loi(ngay("ngaySinh"), "{'ngaySinh':'2026-12-30'}")).containsKey("duLieuToKhai.ngaySinh");
        // 17:00 UTC ngày 28 là 00:00 ngày 29 giờ Việt Nam, tức hôm nay.
        assertThat(loi(ngay("ngaySinh"), "{'ngaySinh':'2026-12-28T17:00:00.000Z'}")).isEmpty();
    }

    @Test
    void thoiHanTamTruTuNgayMaiDenHaiNam() {
        String form = ngay("thoiHanDeNghi");
        assertThat(loi(form, "{'thoiHanDeNghi':'2026-12-29'}")).containsKey("duLieuToKhai.thoiHanDeNghi");
        assertThat(loi(form, "{'thoiHanDeNghi':'2028-12-30'}")).containsKey("duLieuToKhai.thoiHanDeNghi");
        assertThat(loi(form, "{'thoiHanDeNghi':'2026-12-30'}")).isEmpty();
        assertThat(loi(form, "{'thoiHanDeNghi':'2028-12-29'}")).isEmpty();
    }

    @Test
    void ngayKhongDocDuocLaSaiDinhDang() {
        assertThat(loi(ngay("ngaySinh"), "{'ngaySinh':'31/02/2000'}")).containsKey("duLieuToKhai.ngaySinh");
        assertThat(loi(ngay("ngaySinh"), "{'ngaySinh':20000101}")).containsKey("duLieuToKhai.ngaySinh");
    }

    @Test
    void bangKiemTraTungDong() {
        String form = "{'type':'datagrid','key':'ds','label':'Danh sách','components':[" + HO_TEN + "]}";
        assertThat(loi(form, "{}")).containsOnlyKeys("duLieuToKhai.ds[0].hoTen");
        assertThat(loi(form, "{'ds':[{'hoTen':'An'},{}]}")).containsOnlyKeys("duLieuToKhai.ds[1].hoTen");
        String coTheTrong = form.replace("'type':'datagrid'", "'type':'datagrid','initEmpty':true");
        assertThat(loi(coTheTrong, "{}")).isEmpty();
        assertThat(loi(coTheTrong.replace("'initEmpty':true", "'initEmpty':true,'validate':{'required':true}"), "{'ds':[]}"))
                .containsOnlyKeys("duLieuToKhai.ds");
    }
}
