/* Phá từng ô của tờ khai hợp lệ trên biểu mẫu thật của 3 thủ tục (mức A, DD-API-CIT-007). */
package vn.tthc.citizen.hoso;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.assertj.core.api.SoftAssertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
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
    @ValueSource(strings = {"TAM_TRU", "TAM_VANG", "GPLX"})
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

    @ParameterizedTest
    @ValueSource(strings = {"{}", "null", "[]", "\"abc\"", "1"})
    void toKhaiKhongPhaiDoiTuongHopLeThiBiTuChoi(String duLieu) {
        for (String maThuTuc : List.of("TAM_TRU", "TAM_VANG", "GPLX")) {
            String mau = jdbc.queryForObject(SQL_BIEU_MAU, String.class, maThuTuc);
            assertThat(kiemTra.kiemTra(mau, duLieu)).as(maThuTuc).isNotEmpty();
        }
    }

    /** Dữ liệu điền sẵn mà lệch mã trong danh sách thì người dân bị từ chối oan. */
    @Test
    void duLieuDienSanKhongBiBaoSai() {
        SoftAssertions kiem = new SoftAssertions();
        for (String maThuTuc : List.of("TAM_TRU", "TAM_VANG", "GPLX")) {
            // Một số ô chỉ được điền sẵn khi đã chọn đối tượng kê khai hoặc loại nơi cư trú.
            String daChon = switch (maThuTuc) {
                case "TAM_TRU" -> "{\"doiTuongKhai\":\"CHINH_CHU\"}";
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

    @Test
    void oKhoaSanTrenBieuMauThatKhongDoiDuoc() {
        String mau = jdbc.queryForObject(SQL_BIEU_MAU, String.class, "TAM_TRU");
        ObjectNode duLieu = (ObjectNode) json.readTree(ToKhaiMau.cua("TAM_TRU"));
        duLieu.put("trangThaiXacNhan", "Đã xác nhận").put("mucLePhi", 0);
        assertThat(kiemTra.kiemTra(mau, duLieu.toString()))
                .containsOnlyKeys("duLieuToKhai.trangThaiXacNhan", "duLieuToKhai.mucLePhi");
        duLieu.put("trangThaiXacNhan", "Chưa gửi").put("mucLePhi", 7000);
        assertThat(kiemTra.kiemTra(mau, duLieu.toString())).isEmpty();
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
