/*
 * DD-API-CIT-010 v0.4 – điền sẵn tờ khai từ dữ liệu dân cư, hộ gia đình, GPLX, GKSK (UT-060..063, UT-107, UT-108,
 * UT-110).
 */
package vn.tthc.citizen.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import vn.tthc.citizen.repo.NguoiDungRepository;
import vn.tthc.citizen.security.JwtService;
import vn.tthc.citizen.test.PostgresTestcontainer;
import vn.tthc.citizen.test.TestAccounts;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestcontainer.class)
@ActiveProfiles("test")
class CongDanApiTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;
    @Autowired NguoiDungRepository users;
    @Autowired JwtService jwt;

    JsonNode prefill(String token, String procedureCode) throws Exception {
        String body = mvc.perform(get("/api/citizen-registry/me/prefill").header("Authorization", token)
                        .param("procedureCode", procedureCode))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return json.readTree(body);
    }

    static List<String> keys(JsonNode fields) {
        List<String> keys = new ArrayList<>();
        fields.forEach(f -> keys.add(f.get("key").asString()));
        return keys;
    }

    static JsonNode findField(JsonNode fields, String key) {
        for (JsonNode f : fields) {
            if (key.equals(f.get("key").asString())) return f;
        }
        return null;
    }

    @Test
    void UT_060_tam_tru_prefill_for_001090000001() throws Exception {
        JsonNode res = prefill(TestAccounts.token(mvc, json, "001090000001"), "TAM_TRU");
        assertThat(res.get("found").asBoolean()).isTrue();
        JsonNode fields = res.get("fields");
        assertThat(keys(fields)).containsExactly("soDinhDanh", "hoTen", "ngaySinh", "gioiTinh", "sdtLienHe", "email");
        assertThat(fields.get(0).get("value").asString()).isEqualTo("001090000001");
        assertThat(fields.get(0).get("lock").asBoolean()).isTrue();
        assertThat(fields.get(1).get("value").asString()).isEqualTo("Nguyễn Văn An");
        assertThat(fields.get(1).get("lock").asBoolean()).isTrue();
        assertThat(fields.get(2).get("value").asString()).isEqualTo("1990-05-20T00:00:00+07:00");
        assertThat(fields.get(3).get("value").asString()).isEqualTo("NAM");
        assertThat(fields.get(4).get("value").asString()).isEqualTo("0912345601");
        assertThat(fields.get(4).get("lock").asBoolean()).isFalse();
        assertThat(fields.get(5).get("value").asString()).isEqualTo("nguyen.van.an@example.vn");
        assertThat(fields.get(5).get("lock").asBoolean()).isFalse();
        for (JsonNode f : fields) {
            assertThat(f.get("prefillWhen").get("key").asString()).isEqualTo("doiTuongKhai");
            assertThat(f.get("prefillWhen").get("eq").asString()).isEqualTo("CHINH_CHU");
        }
    }

    @Test
    void UT_061_tam_vang_prefill_has_conditional_address_as_numbers() throws Exception {
        JsonNode fields = prefill(TestAccounts.token(mvc, json, "001090000002"), "TAM_VANG").get("fields");
        List<JsonNode> tinh = new ArrayList<>();
        JsonNode quocTich = null;
        for (JsonNode f : fields) {
            if (f.get("key").asString().equals("tinhCuTru")) tinh.add(f);
            if (f.get("key").asString().equals("quocTich")) quocTich = f;
        }
        assertThat(tinh).hasSize(2);
        assertThat(tinh.get(0).get("when").get("eq").asString()).isEqualTo("THUONG_TRU");
        assertThat(tinh.get(0).get("value").isNumber()).isTrue();
        assertThat(tinh.get(0).get("value").asInt()).isEqualTo(1);
        assertThat(tinh.get(1).get("when").get("eq").asString()).isEqualTo("TAM_TRU");
        assertThat(tinh.get(1).get("value").isNumber()).isTrue();
        List<Integer> xa = new ArrayList<>();
        fields.forEach(f -> { if (f.get("key").asString().equals("xaCuTru")) xa.add(f.get("value").asInt()); });
        assertThat(xa).containsExactly(4, 8);
        assertThat(quocTich.get("value").asString()).isEqualTo("Việt Nam");
        assertThat(findField(fields, "emailThongBao").get("lock").asBoolean()).isFalse();
        assertThat(findField(fields, "emailKetQua").get("lock").asBoolean()).isFalse();
    }

    @Test
    void UT_062_account_without_registry_record_gets_only_contact_fields_or_none() throws Exception {
        String token = TestAccounts.registerActive(mvc, json, jdbc, "079199001234");
        JsonNode res = prefill(token, "GPLX");
        assertThat(res.get("found").asBoolean()).isTrue();
        assertThat(keys(res.get("fields"))).containsExactly("hoTenLienHe", "soDienThoaiLienHe", "thuDienTu");
        for (JsonNode f : res.get("fields")) {
            assertThat(f.get("lock").asBoolean()).isFalse();
        }
        assertThat(findField(res.get("fields"), "soCccd")).isNull();
        assertThat(findField(res.get("fields"), "soGplx")).isNull();
        assertThat(findField(res.get("fields"), "soGkskDienTu")).isNull();
    }

    @Test
    void UT_063_invalid_requests() throws Exception {
        String token = TestAccounts.token(mvc, json, "001090000001");
        mvc.perform(get("/api/citizen-registry/me/prefill").header("Authorization", token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MSG-E006"))
                .andExpect(jsonPath("$.fields.procedureCode").value("Vui lòng chọn thủ tục."));
        mvc.perform(get("/api/citizen-registry/me/prefill").header("Authorization", token).param("procedureCode", "XYZ"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("MSG-E010"))
                .andExpect(jsonPath("$.message").value("Không tìm thấy thủ tục."));
        mvc.perform(get("/api/citizen-registry/me/prefill").param("procedureCode", "TAM_TRU"))
                .andExpect(status().isUnauthorized());
        String officer = "Bearer " + jwt.issue(users.findByUsername("canbo1").orElseThrow()).value();
        mvc.perform(get("/api/citizen-registry/me/prefill").header("Authorization", officer)
                        .param("procedureCode", "TAM_TRU"))
                .andExpect(status().isForbidden());
    }

    @Test
    void UT_107_gplx_prefill_for_001090000001() throws Exception {
        JsonNode res = prefill(TestAccounts.token(mvc, json, "001090000001"), "GPLX");
        assertThat(res.get("found").asBoolean()).isTrue();
        JsonNode fields = res.get("fields");
        assertThat(findField(fields, "soGplx").get("value").asString()).isEqualTo("012090000001");
        assertThat(findField(fields, "soGplx").get("lock").asBoolean()).isTrue();
        assertThat(findField(fields, "hangGplx").get("value").asString()).isEqualTo("B");
        assertThat(findField(fields, "donViCapGplx").get("value").asString()).isEqualTo("Cục Cảnh sát giao thông");
        assertThat(findField(fields, "ngayCapGplx").get("value").asString()).isEqualTo("2017-01-15T00:00:00+07:00");
        assertThat(findField(fields, "ngayHetHanGplx").get("value").asString()).isEqualTo("2027-01-15T00:00:00+07:00");
        assertThat(findField(fields, "ngayTrungTuyen").get("value").asString()).isEqualTo("2017-01-10T00:00:00+07:00");
    }

    @Test
    void UT_108_gksk_prefill_valid_vs_expired() throws Exception {
        JsonNode fields1 = prefill(TestAccounts.token(mvc, json, "001090000001"), "GPLX").get("fields");
        JsonNode gksk1 = findField(fields1, "soGkskDienTu");
        assertThat(gksk1).isNotNull();
        assertThat(gksk1.get("value").asString()).isEqualTo("GKSK-2026-0001");
        assertThat(gksk1.get("lock").asBoolean()).isFalse();
        assertThat(findField(fields1, "noiKhamBenh").get("value").asString()).isEqualTo("Bệnh viện Bạch Mai");

        JsonNode fields2 = prefill(TestAccounts.token(mvc, json, "001090000002"), "GPLX").get("fields");
        assertThat(findField(fields2, "soGkskDienTu")).isNull();
    }

    @Test
    void UT_110_household_address_overrides_cong_dan_on_tam_vang() throws Exception {
        String cccd = "079199009110";
        UUID adminId = UUID.fromString("251443e3-c1c9-439a-9581-b21f6bfdaf10");
        UUID hkId = UUID.randomUUID();
        UUID ttId = UUID.randomUUID();
        try {
            jdbc.update("""
                    INSERT INTO CONG_DAN (SO_CCCD, HO_TEN, NGAY_SINH, GIOI_TINH, QUOC_TICH,
                        MA_TINH_THUONG_TRU, TEN_TINH_THUONG_TRU, MA_XA_THUONG_TRU, TEN_XA_THUONG_TRU, DIA_CHI_THUONG_TRU,
                        MA_TINH_HIEN_TAI, TEN_TINH_HIEN_TAI, MA_XA_HIEN_TAI, TEN_XA_HIEN_TAI, DIA_CHI_HIEN_TAI,
                        NGUOI_TAO, NGUOI_SUA)
                    VALUES (?, 'Công Dân Hộ Gia Đình', '1991-01-01', 'NAM', 'Việt Nam',
                        79, 'TP Hồ Chí Minh', 26740, 'Phường Tân Định', 'ĐC dân cư',
                        79, 'TP Hồ Chí Minh', 26743, 'Phường Đa Kao', 'ĐC hiện tại cũ',
                        ?, ?)""", cccd, adminId, adminId);
            jdbc.update("""
                    INSERT INTO HO_GIA_DINH (ID, MA_HO, LOAI_HO, SO_CCCD_CHU_HO, MA_TINH, TEN_TINH, MA_XA, TEN_XA,
                        DIA_CHI_CHI_TIET, HIEU_LUC_TU, TRANG_THAI, NGUOI_TAO, NGUOI_SUA)
                    VALUES (?, 'HK-TEST-110', 'THUONG_TRU', ?, 1, 'Thành phố Hà Nội', 4, 'Phường Ba Đình',
                        'ĐC hộ gia đình', '2022-01-01', 'ACTIVE', ?, ?)""", hkId, cccd, adminId, adminId);
            jdbc.update("""
                    INSERT INTO THANH_VIEN_HO (ID, ID_HO_GIA_DINH, SO_CCCD, QUAN_HE_VOI_CHU_HO, NGAY_VAO_HO,
                        DANG_CU_TRU, NGUOI_TAO, NGUOI_SUA)
                    VALUES (gen_random_uuid(), ?, ?, 'CHU_HO', '2022-01-01', TRUE, ?, ?)""", hkId, cccd, adminId, adminId);
            jdbc.update("""
                    INSERT INTO HO_GIA_DINH (ID, MA_HO, LOAI_HO, SO_CCCD_CHU_HO, MA_TINH, TEN_TINH, MA_XA, TEN_XA,
                        DIA_CHI_CHI_TIET, HIEU_LUC_TU, TRANG_THAI, NGUOI_TAO, NGUOI_SUA)
                    VALUES (?, 'TT-TEST-110', 'TAM_TRU', ?, 1, 'Thành phố Hà Nội', 8, 'Phường Ngọc Hà',
                        'ĐC tạm trú mới', '2026-01-01', 'ACTIVE', ?, ?)""", ttId, cccd, adminId, adminId);
            jdbc.update("""
                    INSERT INTO THANH_VIEN_HO (ID, ID_HO_GIA_DINH, SO_CCCD, QUAN_HE_VOI_CHU_HO, NGAY_VAO_HO,
                        DANG_CU_TRU, NGUOI_TAO, NGUOI_SUA)
                    VALUES (gen_random_uuid(), ?, ?, 'CHU_HO', '2026-01-01', TRUE, ?, ?)""", ttId, cccd, adminId, adminId);

            String token = TestAccounts.registerActive(mvc, json, jdbc, cccd);
            JsonNode fields = prefill(token, "TAM_VANG").get("fields");
            List<Integer> tinh = new ArrayList<>();
            List<Integer> xa = new ArrayList<>();
            List<String> diaChi = new ArrayList<>();
            for (JsonNode f : fields) {
                if ("tinhCuTru".equals(f.get("key").asString())) tinh.add(f.get("value").asInt());
                if ("xaCuTru".equals(f.get("key").asString())) xa.add(f.get("value").asInt());
                if ("diaChiCuTru".equals(f.get("key").asString())) diaChi.add(f.get("value").asString());
            }
            assertThat(tinh).containsExactly(1, 1);
            assertThat(xa).containsExactly(4, 8);
            assertThat(diaChi).containsExactly("ĐC hộ gia đình", "ĐC tạm trú mới");
        } finally {
            jdbc.update("DELETE FROM THANH_VIEN_HO WHERE SO_CCCD = ?", cccd);
            jdbc.update("DELETE FROM HO_GIA_DINH WHERE ID IN (?, ?)", hkId, ttId);
            jdbc.update("DELETE FROM NGUOI_DUNG WHERE SO_CCCD = ?", cccd);
            jdbc.update("DELETE FROM CONG_DAN WHERE SO_CCCD = ?", cccd);
        }
    }
}
