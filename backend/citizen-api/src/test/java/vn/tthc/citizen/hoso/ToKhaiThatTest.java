/* Phá từng ô của tờ khai hợp lệ trên biểu mẫu thật của 4 thủ tục (mức A, DD-API-CIT-007). */
package vn.tthc.citizen.hoso;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;
import org.assertj.core.api.SoftAssertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;
import vn.tthc.citizen.dancu.DienSanService;
import vn.tthc.citizen.test.PostgresTestcontainer;
import vn.tthc.citizen.test.ToKhaiMau;
import vn.tthc.citizen.thutuc.ThuTucRepository;

@SpringBootTest
@Import(PostgresTestcontainer.class)
@ActiveProfiles("test")
class ToKhaiThatTest {

    @Autowired KiemTraToKhai kiemTra;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;
    @Autowired DienSanService dienSan;
    @Autowired ThuTucRepository thuTucRepository;

    static final String SQL_BIEU_MAU = """
            SELECT b.BIEU_MAU_JSON::text FROM BIEU_MAU_THU_TUC b JOIN THU_TUC t ON t.ID = b.ID_THU_TUC AND t.PHIEN_BAN = b.PHIEN_BAN
             WHERE t.MA_THU_TUC = ?""";

    String bieuMau;

    @ParameterizedTest
    @ValueSource(strings = {"TAM_TRU", "TAM_VANG", "GPLX", "THUONG_TRU"})
    void phaTungOThiBiTuChoi(String maThuTuc) {
        bieuMau = jdbc.queryForObject(SQL_BIEU_MAU, String.class, maThuTuc);
        ObjectNode hopLe = (ObjectNode) json.readTree(ToKhaiMau.cua(maThuTuc));
        assertThat(kiemTra.kiemTra(bieuMau, hopLe.toString())).as("tờ khai mẫu").isEmpty();

        Map<String, JsonNode> cacO = new LinkedHashMap<>();
        gomO(json.readTree(bieuMau), cacO);
        SoftAssertions kiem = new SoftAssertions();
        int soOBatBuoc = 0;
        for (String khoa : hopLe.propertyNames()) {
            JsonNode o = cacO.get(khoa);
            if (o == null) continue;
            String loai = o.path("type").asString("");
            List<String> giaTriHong = new ArrayList<>();
            if (o.path("validate").path("required").asBoolean(false)) {
                soOBatBuoc++;
                giaTriHong.addAll(loai.equals("checkbox") ? List.of("null", "false") : List.of("null", "\"\"", "\"  \"", "[]", "{}"));
                ObjectNode thieu = hopLe.deepCopy();
                thieu.remove(khoa);
                kiemO(kiem, thieu, khoa, "bị xóa");
            }
            if (!loai.equals("checkbox")) giaTriHong.addAll(List.of("{\"x\":1}", "[\"a\"]", "true", "\"" + "a".repeat(5001) + "\""));
            boolean danhSachCoDinh = loai.equals("radio") && !o.path("values").isEmpty()
                    || loai.equals("select") && !o.path("data").path("values").isEmpty();
            if (danhSachCoDinh) giaTriHong.add("\"GIA_TRI_BIA\"");
            if (loai.equals("number")) giaTriHong.add("\"abc\"");
            if (loai.equals("datetime")) giaTriHong.addAll(List.of("\"31/02/2000\"", "20000101"));
            for (String giaTri : giaTriHong) {
                ObjectNode hong = hopLe.deepCopy();
                hong.set(khoa, json.readTree(giaTri));
                kiemO(kiem, hong, khoa, giaTri.length() > 40 ? "chuỗi quá dài" : giaTri);
            }
        }
        assertThat(soOBatBuoc).as("số ô bắt buộc đã phá").isGreaterThan(5);
        kiem.assertAll();
    }

    /** Mỗi dòng: thủ tục, phần khác tờ khai mẫu (null là bỏ ô), các ô phải báo lỗi (trống là hợp lệ). */
    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '`', textBlock = """
            TAM_TRU     | {"dienChoO":"NHA_CUA_MINH"} |
            TAM_TRU     | {"dienChoO":"O_VOI_NGUOI_THAN"} |
            TAM_TRU     | {"dienChoO":"THUE_MUON_O_NHO"} |
            TAM_TRU     | {"dienChoO":"KHAC"} | dienChoO
            TAM_TRU     | {"noiThuongTru":null,"tamTruTuNgay":null} | noiThuongTru tamTruTuNgay
            TAM_TRU     | {"truongHop":"THEO_DANH_SACH"} | truongHop
            THUONG_TRU  | {"dienChoO":"NHA_CUA_MINH"} |
            THUONG_TRU  | {"dienChoO":"O_VOI_NGUOI_THAN"} |
            THUONG_TRU  | {"dienChoO":"THUE_MUON_O_NHO","dienTichSan":40,"soNguoiCungO":3} |
            THUONG_TRU  | {"dienChoO":"THUE_MUON_O_NHO","dienTichSan":"abc","soNguoiCungO":"abc"} | dienTichSan soNguoiCungO
            THUONG_TRU  | {"dienChoO":null} | dienChoO
            THUONG_TRU  | {"dinhCuNuocNgoai":true,"danToc":"KINH","soHoChieu":"B1","ngayCapHoChieu":"2020-01-01","coQuanCapHoChieu":"Mẫu","hoChieuCoGiaTriDenNgay":"2030-01-01","ngheNghiepNuocNgoai":"Mẫu","noiLamViecNuocNgoai":"Mẫu","quocGiaCuTruTruoc":"US","noiCuTruNuocNgoai":"Mẫu","tinhNoiOHienTai":1,"xaNoiOHienTai":4,"diaChiNoiOHienTai":"Mẫu"} |
            THUONG_TRU  | {"dinhCuNuocNgoai":true} | danToc soHoChieu ngayCapHoChieu coQuanCapHoChieu hoChieuCoGiaTriDenNgay ngheNghiepNuocNgoai noiLamViecNuocNgoai quocGiaCuTruTruoc noiCuTruNuocNgoai tinhNoiOHienTai xaNoiOHienTai diaChiNoiOHienTai
            TAM_VANG    | {"dienTamVang":"DIEM_A"} |
            TAM_VANG    | {"dienTamVang":"DIEM_B"} |
            TAM_VANG    | {"dienTamVang":"DIEM_C"} |
            TAM_VANG    | {"dienTamVang":"DIEM_E"} | dienTamVang
            TAM_VANG    | {"khaiThay":true,"hoTenNguoiDi":"Mẫu","ngaySinhNguoiDi":"2015-01-01","soDdcnNguoiDi":"001215000001","quanHeVoiNguoiDi":"CHA"} |
            TAM_VANG    | {"khaiThay":true} | hoTenNguoiDi ngaySinhNguoiDi soDdcnNguoiDi quanHeVoiNguoiDi
            TAM_VANG    | {"noiDen":"NUOC_NGOAI","tinhNoiDen":null,"xaNoiDen":null,"quocGiaNoiDen":"JP"} |
            TAM_VANG    | {"noiDen":"NUOC_NGOAI","tinhNoiDen":null,"xaNoiDen":null} | quocGiaNoiDen
            GPLX        | {"loaiDichVu":"CAP_LAI","lyDoCapDoi":null,"lyDoCapLai":"MAT_CON_HAN"} |
            GPLX        | {"loaiDichVu":"CAP_LAI","lyDoCapDoi":null} | lyDoCapLai
            GPLX        | {"lyDoCapDoi":null} | lyDoCapDoi
            GPLX        | {"nguoiNuocNgoai":true,"soCccd":null,"quocTich":"Mẫu","soHoChieu":"B1","ngayHetHanHoChieu":"2030-01-01"} |
            GPLX        | {"nguoiNuocNgoai":true,"soCccd":null} | quocTich soHoChieu ngayHetHanHoChieu
            GPLX        | {"loaiGksk":"GKSK_CHUNG_THUC","soGkskDienTu":null} |
            GPLX        | {"soGkskDienTu":null} | soGkskDienTu
            GPLX        | {"thayDoiCccd":true,"soCccdMoi":"001090000009","thayDoiNoiThuongTru":true,"tinhThuongTruMoi":1,"phuongXaThuongTruMoi":4} |
            GPLX        | {"thayDoiCccd":true,"soCccdMoi":"123","thayDoiNoiThuongTru":true} | soCccdMoi tinhThuongTruMoi phuongXaThuongTruMoi
            """)
    void tungDienCuaMoiThuTuc(String maThuTuc, String khacMau, String cacOLoi) {
        String mau = jdbc.queryForObject(SQL_BIEU_MAU, String.class, maThuTuc);
        ObjectNode toKhai = (ObjectNode) json.readTree(ToKhaiMau.cua(maThuTuc));
        json.readTree(khacMau).properties().forEach(muc -> {
            if (muc.getValue().isNull()) toKhai.remove(muc.getKey());
            else toKhai.set(muc.getKey(), muc.getValue());
        });
        List<String> kyVong = cacOLoi == null ? List.of() : Stream.of(cacOLoi.split(" ")).map(o -> "duLieuToKhai." + o).toList();
        assertThat(kiemTra.kiemTra(mau, toKhai.toString()).keySet()).containsExactlyInAnyOrderElementsOf(kyVong);
    }

    /** Hồ sơ tạo trước V31 được kiểm tra theo biểu mẫu cũ, nên không bị đòi các ô mới. */
    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            TAM_TRU    | noiThuongTru dienChoO tamTruTuNgay
            THUONG_TRU | dienChoO
            TAM_VANG   | dienTamVang
            GPLX       | soGkskDienTu
            """)
    void hoSoCuHopLeTheoBieuMauCuDuThieuOMoi(String maThuTuc, String cacOMoi) {
        String bieuMauCu = jdbc.queryForObject("""
                SELECT b.BIEU_MAU_JSON::text FROM BIEU_MAU_THU_TUC b JOIN THU_TUC t ON t.ID = b.ID_THU_TUC
                 WHERE t.MA_THU_TUC = ? AND b.TRANG_THAI = 'ARCHIVED' ORDER BY b.PHIEN_BAN DESC LIMIT 1""", String.class, maThuTuc);
        ObjectNode toKhaiCu = (ObjectNode) json.readTree(ToKhaiMau.cua(maThuTuc));
        List<String> oMoi = List.of(cacOMoi.split(" "));
        oMoi.forEach(toKhaiCu::remove);
        assertThat(kiemTra.kiemTra(bieuMauCu, toKhaiCu.toString())).isEmpty();
        assertThat(kiemTra.kiemTra(jdbc.queryForObject(SQL_BIEU_MAU, String.class, maThuTuc), toKhaiCu.toString()).keySet())
                .containsExactlyInAnyOrderElementsOf(oMoi.stream().map(o -> "duLieuToKhai." + o).toList());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "null", "[]", "\"abc\"", "1"})
    void toKhaiKhongPhaiDoiTuongHopLeThiBiTuChoi(String duLieu) {
        for (String maThuTuc : List.of("TAM_TRU", "TAM_VANG", "GPLX", "THUONG_TRU")) {
            String mau = jdbc.queryForObject(SQL_BIEU_MAU, String.class, maThuTuc);
            assertThat(kiemTra.kiemTra(mau, duLieu)).as(maThuTuc).isNotEmpty();
        }
    }

    /** Dữ liệu điền sẵn mà lệch mã trong danh sách thì người dân bị từ chối oan. */
    @Test
    void duLieuDienSanKhongBiBaoSai() {
        SoftAssertions kiem = new SoftAssertions();
        for (String maThuTuc : List.of("TAM_TRU", "TAM_VANG", "GPLX", "THUONG_TRU")) {
            // Một số ô chỉ được điền sẵn khi đã chọn đối tượng kê khai hoặc loại nơi cư trú.
            String daChon = switch (maThuTuc) {
                case "TAM_TRU", "THUONG_TRU" -> "{\"doiTuongKhai\":\"CHINH_CHU\"}";
                case "TAM_VANG" -> "{\"loaiNoiCuTru\":\"THUONG_TRU\"}";
                default -> "{}";
            };
            int soODienSan = 0;
            var thuTuc = thuTucRepository.findByMaThuTucAndDangApDungTrue(maThuTuc).orElseThrow();
            String mau = jdbc.queryForObject(SQL_BIEU_MAU, String.class, maThuTuc);
            for (String soCccd : List.of("001090000001", "001090000002")) {
                String dienSanDuoc = dienSan.khoaTruong(thuTuc, daChon, jdbc.queryForObject("SELECT ID FROM NGUOI_DUNG WHERE TEN_DANG_NHAP = ?", UUID.class, soCccd), true);
                Map<String, String> loi = kiemTra.kiemTra(mau, dienSanDuoc);
                for (String khoa : json.readTree(dienSanDuoc).propertyNames()) {
                    soODienSan++;
                    kiem.assertThat(loi).as(maThuTuc + " " + soCccd + " " + khoa).doesNotContainKey("duLieuToKhai." + khoa);
                }
            }
            assertThat(soODienSan).as(maThuTuc + ": số ô được điền sẵn").isGreaterThan(daChon.equals("{}") ? 0 : 2);
        }
        kiem.assertAll();
    }

    private void kiemO(SoftAssertions kiem, ObjectNode duLieu, String khoa, String moTa) {
        kiem.assertThat(kiemTra.kiemTra(bieuMau, duLieu.toString())).as(khoa + " = " + moTa).containsKey("duLieuToKhai." + khoa);
    }

    /** Gom các ô nhập liệu ngoài bảng theo khóa. */
    private static void gomO(JsonNode nut, Map<String, JsonNode> cacO) {
        if (nut.isObject()) {
            String loai = nut.path("type").asString("");
            if (loai.equals("datagrid")) return;
            if (nut.path("input").asBoolean(false) && !loai.equals("panel")) cacO.put(nut.path("key").asString(""), nut);
        }
        for (JsonNode con : nut.values()) gomO(con, cacO);
    }
}
