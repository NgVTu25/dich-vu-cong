/* DD-API-CIT-010 › QuyUocChung mục 3 – chuẩn hóa trước khi so sánh (UT-064). */
package vn.tthc.citizen.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.text.Normalizer;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.node.JsonNodeFactory;

class GiaTriDanCuTest {

    static final JsonNodeFactory F = JsonNodeFactory.instance;

    @Test
    void UT_064_normalization_rules() {
        String nfd = Normalizer.normalize("Nguyễn Văn An", Normalizer.Form.NFD);
        assertThat(GiaTriDanCu.same("TEXT", F.stringNode("  nguyễn  VĂN an "), nfd)).isTrue();
        assertThat(GiaTriDanCu.same("CODE", F.numberNode(4.0), "4")).isTrue();
        assertThat(GiaTriDanCu.same("CODE", F.numberNode(4), 4)).isTrue();
        LocalDate dob = LocalDate.of(1990, 5, 20);
        assertThat(GiaTriDanCu.same("DATE", F.stringNode("1990-05-19T17:00:00Z"), dob)).isTrue();
        assertThat(GiaTriDanCu.same("DATE", F.stringNode("20/05/1990"), dob)).isTrue();
        assertThat(GiaTriDanCu.same("DATE", F.stringNode("abc"), dob)).isFalse();
        assertThat(GiaTriDanCu.same("ADDRESS_TEXT", F.stringNode("Số 12, ngõ 5. phố Đội Cấn"),
                "số 12 ngõ 5 phố đội cấn")).isTrue();
        assertThat(GiaTriDanCu.isEmpty(F.stringNode("  "))).isTrue();
        assertThat(GiaTriDanCu.isEmpty(F.nullNode())).isTrue();
        assertThat(GiaTriDanCu.isEmpty(F.arrayNode())).isTrue();
        assertThat(GiaTriDanCu.isEmpty(F.stringNode("x"))).isFalse();
        assertThat(GiaTriDanCu.prefillValue("DATE", dob).asString()).isEqualTo("1990-05-20T00:00:00+07:00");
        assertThat(GiaTriDanCu.prefillValue("DATE", java.sql.Date.valueOf(dob)).asString()).isEqualTo("1990-05-20T00:00:00+07:00");
        assertThat(GiaTriDanCu.prefillValue("CODE", 4).isNumber()).isTrue();
    }
}
