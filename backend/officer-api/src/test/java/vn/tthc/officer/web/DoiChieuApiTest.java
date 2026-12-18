/*
 * DD-API-OFF-003 v0.4 – đối chiếu tờ khai với dữ liệu dân cư, hộ gia đình, nhân thân, GPLX, GKSK (UT-069..080,
 * UT-111..116).
 */
package vn.tthc.officer.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import vn.tthc.officer.repo.NguoiDungRepository;
import vn.tthc.officer.security.JwtService;
import vn.tthc.officer.test.Fixtures;
import vn.tthc.officer.test.PostgresTestcontainer;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestcontainer.class)
@ActiveProfiles("test")
@ExtendWith(OutputCaptureExtension.class)
class DoiChieuApiTest {

    static final String TAM_TRU = """
            {"doiTuongKhai":"CHINH_CHU","soDinhDanh":"001090000001","hoTen":"Nguyễn Văn An",
             "ngaySinh":"1990-05-20T00:00:00+07:00","gioiTinh":"NAM","quanHeChuHo":"O_THUE_NHO",
             "soDdcnChuHo":"%s","hoTenChuHo":"%s"}""";

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;
    @Autowired JwtService jwt;
    @Autowired NguoiDungRepository users;

    String officer;

    @BeforeEach
    void setUp() throws Exception {
        Fixtures.clean(jdbc);
        officer = Fixtures.officerToken(mvc, json);
    }

    JsonNode verify(UUID id) throws Exception {
        return json.readTree(mvc.perform(get("/api/applications/{id}/verification", id).header("Authorization", officer))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
    }

    static List<JsonNode> items(JsonNode res, String subject) {
        List<JsonNode> out = new ArrayList<>();
        res.get("items").forEach(i -> { if (i.get("subject").asString().equals(subject)) out.add(i); });
        return out;
    }

    static JsonNode item(JsonNode res, String label) {
        for (JsonNode i : res.get("items")) {
            if (i.get("label").asString().equals(label)) return i;
        }
        return null;
    }

    @Test
    void UT_069_tam_tru_sample_has_one_mismatch() throws Exception {
        UUID id = Fixtures.submitted(jdbc, "TAM_TRU", Fixtures.CONGDAN1, TAM_TRU.formatted("001080000009", "Trần Văn Chủ"));
        JsonNode res = verify(id);
        assertThat(res.get("applicable").asBoolean()).isTrue();
        assertThat(res.get("checkedAt").asString()).isNotEmpty();
        List<JsonNode> nguoi = items(res, "NGUOI_DE_NGHI");
        assertThat(nguoi.stream().filter(i -> "MATCH".equals(i.get("result").asString())).count()).isEqualTo(4);
        assertThat(nguoi.stream().filter(i -> "EMPTY".equals(i.get("result").asString())).count()).isEqualTo(3);
        assertThat(nguoi).noneMatch(i -> i.get("key").asString().equals("quanHeChuHo"));
        List<JsonNode> chuHo = items(res, "CHU_HO_TAM_TRU");
        assertThat(chuHo).extracting(i -> i.get("label").asString())
                .containsExactly("Số ĐDCN chủ hộ", "Đứng tên chủ hộ", "Họ tên chủ hộ");
        assertThat(chuHo).extracting(i -> i.get("result").asString()).containsExactly("MATCH", "MATCH", "MISMATCH");
        assertThat(chuHo.get(2).get("submitted").asString()).isEqualTo("Trần Văn Chủ");
        assertThat(chuHo.get(2).get("registry").asString()).isEqualTo("Trần Minh Chủ");
        assertThat(chuHo.get(1).get("registry").asString()).startsWith("Đứng tên chủ hộ");
        JsonNode s = res.get("summary");
        assertThat(List.of(s.get("match").asInt(), s.get("mismatch").asInt(), s.get("empty").asInt(), s.get("notFound").asInt()))
                .containsExactly(6, 1, 3, 0);
        assertThat(item(res, "Ngày, tháng, năm sinh").get("registry").asString()).isEqualTo("20/05/1990");
    }

    @Test
    void UT_070_unknown_head_is_not_found() throws Exception {
        UUID id = Fixtures.submitted(jdbc, "TAM_TRU", Fixtures.CONGDAN1, TAM_TRU.formatted("001099999999", "Ai Đó"));
        JsonNode res = verify(id);
        JsonNode subject = res.get("subjects").get(1);
        assertThat(subject.get("name").asString()).isEqualTo("CHU_HO_TAM_TRU");
        assertThat(subject.get("found").asBoolean()).isFalse();
        assertThat(items(res, "CHU_HO_TAM_TRU")).allMatch(i -> i.get("result").asString().equals("NOT_FOUND"));
    }

    @Test
    void UT_071_tam_vang_compares_selected_address_only() throws Exception {
        UUID id = Fixtures.submitted(jdbc, "TAM_VANG", Fixtures.CONGDAN2, """
                {"soDdcn":"001090000002","hoTen":"Trần Thị Bình","ngaySinh":"1994-11-02T00:00:00+07:00","gioiTinh":"NU",
                 "quocTich":"Việt Nam","loaiNoiCuTru":"TAM_TRU","tinhCuTru":1,"xaCuTru":8,"diaChiCuTru":""}""");
        JsonNode res = verify(id);
        List<String> keys = new ArrayList<>();
        res.get("items").forEach(i -> keys.add(i.get("key").asString()));
        assertThat(keys).containsOnlyOnce("tinhCuTru", "xaCuTru", "diaChiCuTru");
        JsonNode xa = res.get("items").get(keys.indexOf("xaCuTru"));
        assertThat(xa.get("result").asString()).isEqualTo("MATCH");
        assertThat(xa.get("registry").asString()).isEqualTo("8 – Phường Ngọc Hà");
        assertThat(res.get("items").get(keys.indexOf("diaChiCuTru")).get("result").asString()).isEqualTo("EMPTY");
    }

    @Test
    void UT_072_uses_latest_registry_data() throws Exception {
        UUID id = Fixtures.submitted(jdbc, "TAM_TRU", Fixtures.CONGDAN1, TAM_TRU.formatted("001080000009", "Trần Văn Chủ"));
        jdbc.update("UPDATE CONG_DAN SET HO_TEN = 'Nguyễn Văn Ân' WHERE SO_CCCD = '001090000001'");
        try {
            JsonNode hoTen = items(verify(id), "NGUOI_DE_NGHI").get(1);
            assertThat(hoTen.get("result").asString()).isEqualTo("MISMATCH");
            assertThat(hoTen.get("registry").asString()).isEqualTo("Nguyễn Văn Ân");
        } finally {
            jdbc.update("UPDATE CONG_DAN SET HO_TEN = 'Nguyễn Văn An' WHERE SO_CCCD = '001090000001'");
        }
    }

    @Test
    void UT_073_free_text_address_is_normalized() throws Exception {
        UUID id = Fixtures.submitted(jdbc, "GPLX", Fixtures.CONGDAN1, """
                {"soCccd":"001090000001","hoTen":"Nguyễn Văn An","ngaySinh":"1990-05-20T00:00:00+07:00",
                 "noiThuongTru":"số 12 ngõ 5 phố Đội Cấn, Phường Ba Đình, Thành phố Hà Nội"}""");
        assertThat(item(verify(id), "Nơi thường trú").get("result").asString()).isEqualTo("MATCH");
    }

    @Test
    void UT_074_procedure_without_mapping_is_not_applicable() throws Exception {
        String old = jdbc.queryForObject("SELECT ANH_XA_DIEN_SAN::text FROM THU_TUC WHERE MA_THU_TUC = 'GPLX'", String.class);
        UUID id = Fixtures.submitted(jdbc, "GPLX", Fixtures.CONGDAN1, "{}");
        jdbc.update("UPDATE THU_TUC SET ANH_XA_DIEN_SAN = NULL WHERE MA_THU_TUC = 'GPLX'");
        try {
            JsonNode res = verify(id);
            assertThat(res.get("applicable").asBoolean()).isFalse();
            assertThat(res.get("items")).isEmpty();
        } finally {
            jdbc.update("UPDATE THU_TUC SET ANH_XA_DIEN_SAN = ?::jsonb WHERE MA_THU_TUC = 'GPLX'", old);
        }
    }

    @Test
    void UT_075_draft_or_unknown_returns_404() throws Exception {
        UUID draft = Fixtures.application(jdbc, "TAM_TRU", Fixtures.CONGDAN1, "DRAFT", "{}", null, null);
        for (String id : new String[] {"abc", UUID.randomUUID().toString(), draft.toString()}) {
            mvc.perform(get("/api/applications/{id}/verification", id).header("Authorization", officer))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("MSG-E010"))
                    .andExpect(jsonPath("$.message").value("Không tìm thấy hồ sơ."));
        }
    }

    @Test
    void UT_076_requires_officer_token() throws Exception {
        UUID id = Fixtures.submitted(jdbc, "TAM_TRU", Fixtures.CONGDAN1, "{}");
        mvc.perform(get("/api/applications/{id}/verification", id)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/applications/{id}/verification", id).header("Authorization", Fixtures.citizenToken(jwt, users)))
                .andExpect(status().isForbidden());
    }

    @Test
    void UT_077_logs_counts_without_personal_data(CapturedOutput output) throws Exception {
        UUID id = Fixtures.submitted(jdbc, "TAM_TRU", Fixtures.CONGDAN1, TAM_TRU.formatted("001080000009", "Trần Văn Chủ"));
        verify(id);
        assertThat(output.getAll()).contains("application.verification id=" + id + " match=6 mismatch=1");
        assertThat(output.getAll()).doesNotContain("001090000001").doesNotContain("Nguyễn Văn An");
    }

    @Test
    void UT_079_member_is_not_household_head() throws Exception {
        UUID id = Fixtures.submitted(jdbc, "TAM_TRU", Fixtures.CONGDAN1, TAM_TRU.formatted("001192000002", "Nguyễn Thị Hoa"));
        JsonNode res = verify(id);
        JsonNode head = item(res, "Đứng tên chủ hộ");
        assertThat(head.get("result").asString()).isEqualTo("MISMATCH");
        assertThat(head.get("registry").asString()).isEqualTo("Không đứng tên chủ hộ (chủ hộ: Nguyễn Văn An)");
        assertThat(item(res, "Họ tên chủ hộ").get("result").asString()).isEqualTo("MATCH");
    }

    @Test
    void UT_080_relation_checked_when_declarant_belongs_to_household() throws Exception {
        String form = """
                {"doiTuongKhai":"CHINH_CHU","soDinhDanh":"001090000002","hoTen":"Trần Thị Bình",
                 "ngaySinh":"1994-11-02T00:00:00+07:00","gioiTinh":"NU","quanHeChuHo":"%s",
                 "soDdcnChuHo":"001065000005","hoTenChuHo":"Trần Văn Bảo"}""";
        JsonNode match = item(verify(Fixtures.submitted(jdbc, "TAM_TRU", Fixtures.CONGDAN2, form.formatted("CON"))),
                "Quan hệ với chủ hộ");
        assertThat(match.get("result").asString()).isEqualTo("MATCH");
        JsonNode mismatch = item(verify(Fixtures.submitted(jdbc, "TAM_TRU", Fixtures.CONGDAN2, form.formatted("VO_CHONG"))),
                "Quan hệ với chủ hộ");
        assertThat(mismatch.get("result").asString()).isEqualTo("MISMATCH");
        assertThat(mismatch.get("registry").asString()).isEqualTo("CON");
    }

    @Test
    void UT_111_same_household_check_on_datagrid() throws Exception {
        String form = """
                {"doiTuongKhai":"CHINH_CHU","soDinhDanh":"001090000001","hoTen":"Nguyễn Văn An",
                 "ngaySinh":"1990-05-20T00:00:00+07:00","gioiTinh":"NAM",
                 "soDdcnChuHo":"001080000009","hoTenChuHo":"Trần Minh Chủ",
                 "thanhVienCungThayDoi":[
                   {"soDdcn":"001192000002","hoTen":"Nguyễn Thị Hoa"},
                   {"soDdcn":"001090000002","hoTen":"Trần Thị Bình"}
                 ]}""";
        JsonNode res = verify(Fixtures.submitted(jdbc, "TAM_TRU", Fixtures.CONGDAN1, form));
        JsonNode same1 = item(res, "Cùng hộ gia đình với người đề nghị #1");
        JsonNode same2 = item(res, "Cùng hộ gia đình với người đề nghị #2");
        assertThat(same1.get("result").asString()).isEqualTo("MATCH");
        assertThat(same2.get("result").asString()).isEqualTo("MISMATCH");
    }

    @Test
    void UT_112_within_head_term_boundary() throws Exception {
        String template = """
                {"doiTuongKhai":"CHINH_CHU","soDinhDanh":"001090000001","hoTen":"Nguyễn Văn An",
                 "ngaySinh":"1990-05-20T00:00:00+07:00","gioiTinh":"NAM",
                 "soDdcnChuHo":"001080000009","hoTenChuHo":"Trần Minh Chủ",
                 "thoiHanTamTruDenNgay":"%s"}""";
        JsonNode ok = item(verify(Fixtures.submitted(jdbc, "TAM_TRU", Fixtures.CONGDAN1,
                template.formatted("2027-12-31T00:00:00+07:00"))), "Thời hạn tạm trú đề nghị");
        assertThat(ok.get("result").asString()).isEqualTo("MATCH");

        JsonNode over = item(verify(Fixtures.submitted(jdbc, "TAM_TRU", Fixtures.CONGDAN1,
                template.formatted("2028-01-01T00:00:00+07:00"))), "Thời hạn tạm trú đề nghị");
        assertThat(over.get("result").asString()).isEqualTo("MISMATCH");
        assertThat(over.get("registry").asString()).contains("31/12/2027");
    }

    @Test
    void UT_113_consent_role_check() throws Exception {
        String form = """
                {"doiTuongKhai":"CHINH_CHU","soDinhDanh":"001090000002","hoTen":"Trần Thị Bình",
                 "ngaySinh":"1994-11-02T00:00:00+07:00","gioiTinh":"NU",
                 "soDdcnChuHo":"001080000009","hoTenChuHo":"Trần Minh Chủ",
                 "danhSachXinYKien":[
                   {"soDdcn":"001065000005","hoTen":"Trần Văn Bảo","vaiTro":"CHA_ME_GIAM_HO"},
                   {"soDdcn":"001065000005","hoTen":"Trần Văn Bảo","vaiTro":"CHU_HO"}
                 ]}""";
        JsonNode res = verify(Fixtures.submitted(jdbc, "TAM_TRU", Fixtures.CONGDAN2, form));
        assertThat(item(res, "Vai trò xin ý kiến #1").get("result").asString()).isEqualTo("MATCH");
        assertThat(item(res, "Vai trò xin ý kiến #2").get("result").asString()).isEqualTo("MISMATCH");
    }

    @Test
    void UT_118_consent_role_owner_matches_household_owner() throws Exception {
        String form = """
                {"doiTuongKhai":"CHINH_CHU","soDinhDanh":"001090000002","hoTen":"Trần Thị Bình",
                 "soDdcnChuHo":"001090000002","hoTenChuHo":"Trần Thị Bình",
                 "danhSachXinYKien":[{"soDdcn":"001080000009","hoTen":"Trần Minh Chủ","vaiTro":"CHU_SO_HUU"}]}""";
        JsonNode res = verify(Fixtures.submitted(jdbc, "TAM_TRU", Fixtures.CONGDAN2, form));
        assertThat(item(res, "Vai trò xin ý kiến #1").get("result").asString()).isEqualTo("MATCH");
    }

    @Test
    void UT_114_gplx_fields_and_status_match() throws Exception {
        String form = """
                {"soCccd":"001090000001","hoTen":"Nguyễn Văn An","ngaySinh":"1990-05-20T00:00:00+07:00",
                 "soGplx":"012090000001","hangGplx":"B","donViCapGplx":"Cục Cảnh sát giao thông",
                 "ngayCapGplx":"2017-01-15T00:00:00+07:00","ngayHetHanGplx":"2027-01-15T00:00:00+07:00",
                 "ngayTrungTuyen":"2017-01-10T00:00:00+07:00"}""";
        JsonNode res = verify(Fixtures.submitted(jdbc, "GPLX", Fixtures.CONGDAN1, form));
        List<JsonNode> gplxItems = items(res, "GIAY_PHEP_LAI_XE");
        assertThat(gplxItems).isNotEmpty().allMatch(i -> "MATCH".equals(i.get("result").asString()));
    }

    @Test
    void UT_115_gplx_suspended_is_mismatch() throws Exception {
        UUID id = Fixtures.submitted(jdbc, "GPLX", Fixtures.CONGDAN2, """
                {"soCccd":"001090000002","soGplx":"012090000002"}""");
        JsonNode status = item(verify(id), "Tình trạng GPLX (không bị tước/thu hồi)");
        assertThat(status.get("result").asString()).isEqualTo("MISMATCH");
        assertThat(status.get("registry").asString()).contains("SUSPENDED").contains("01/06/2027");
    }

    @Test
    void UT_116_health_cert_valid_vs_expired() throws Exception {
        JsonNode ok = item(verify(Fixtures.submitted(jdbc, "GPLX", Fixtures.CONGDAN1,
                "{\"soCccd\":\"001090000001\",\"soGkskDienTu\":\"GKSK-2026-0001\"}")),
                "Hiệu lực GKSK điện tử");
        assertThat(ok.get("result").asString()).isEqualTo("MATCH");

        JsonNode exp = item(verify(Fixtures.submitted(jdbc, "GPLX", Fixtures.CONGDAN2,
                "{\"soCccd\":\"001090000002\",\"soGkskDienTu\":\"GKSK-2024-0002\"}")),
                "Hiệu lực GKSK điện tử");
        assertThat(exp.get("result").asString()).isEqualTo("MISMATCH");
        assertThat(exp.get("registry").asString()).contains("10/01/2025");
    }

    @Test
    void UT_143_verification_reports_basic_info_match() throws Exception {
        UUID mismatchApp = Fixtures.submitted(jdbc, "TAM_TRU", Fixtures.CONGDAN1,
                "{\"soDinhDanh\":\"001090000001\",\"hoTen\":\"Nguyễn Văn Sai\",\"sdtLienHe\":\"0999999999\"}");
        JsonNode mismatchRes = verify(mismatchApp);
        assertThat(mismatchRes.get("basicInfoMatched").asBoolean()).isFalse();
        List<String> mm = new ArrayList<>();
        mismatchRes.get("basicInfoMismatches").forEach(n -> mm.add(n.asString()));
        assertThat(mm).containsExactly("Họ và tên", "Số điện thoại");

        UUID tamVangOk = Fixtures.submitted(jdbc, "TAM_VANG", Fixtures.CONGDAN1,
                "{\"soDdcn\":\"001090000001\",\"hoTen\":\"Nguyễn Văn An\"}");
        JsonNode okRes = verify(tamVangOk);
        assertThat(okRes.get("basicInfoMatched").asBoolean()).isTrue();
        assertThat(okRes.get("basicInfoMismatches")).isEmpty();
    }
}
