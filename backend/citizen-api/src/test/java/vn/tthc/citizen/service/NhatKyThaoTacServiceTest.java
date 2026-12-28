/** Kiểm thử hàng chờ và ghi lô của NhatKyThaoTacService (F-CM-007), giả lập JDBC. */
package vn.tthc.citizen.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mockito;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.transaction.PlatformTransactionManager;
import vn.tthc.citizen.domain.DongNhatKy;
import vn.tthc.citizen.domain.ThaoTac;

@ExtendWith(OutputCaptureExtension.class)
class NhatKyThaoTacServiceTest {

    /** CSDL giả: đếm số lần gọi, giữ các dòng đã ghi, lỗi theo yêu cầu. */
    static class CsdlGia {
        final List<SqlParameterSource> daGhi = new CopyOnWriteArrayList<>();
        final AtomicInteger soLanGoi = new AtomicInteger();
        volatile int soLanLoi;
        volatile boolean treoTuLanHai;
        final NamedParameterJdbcTemplate jdbc = mock(NamedParameterJdbcTemplate.class);

        CsdlGia() {
            Mockito.when(jdbc.batchUpdate(anyString(), any(SqlParameterSource[].class))).thenAnswer(goi -> {
                SqlParameterSource[] lo = goi.getArgument(1);
                int lan = soLanGoi.incrementAndGet();
                if (treoTuLanHai) Thread.sleep(lan == 1 ? 500 : 15_000);
                if (lan <= soLanLoi) throw new DataAccessResourceFailureException("CSDL lỗi");
                for (SqlParameterSource dong : lo) {
                    if (String.valueOf(dong.getValue("chiTiet")).length() > 100) {
                        throw new DataIntegrityViolationException("quá dài");
                    }
                }
                daGhi.addAll(List.of(lo));
                return new int[lo.length];
            });
        }

        NhatKyThaoTacService taoService(Duration chuKy, int sucChua) {
            return new NhatKyThaoTacService(jdbc, mock(PlatformTransactionManager.class), chuKy, sucChua);
        }
    }

    static DongNhatKy dong(String chiTiet) {
        return DongNhatKy.veTaiKhoan(ThaoTac.ACCOUNT_VIEW, UUID.randomUUID(), UUID.randomUUID(), chiTiet);
    }

    static List<DongNhatKy> ghiSau(NhatKyThaoTacService service, int soDong) {
        List<DongNhatKy> daThem = new ArrayList<>();
        for (int i = 0; i < soDong; i++) {
            daThem.add(dong(null));
            service.ghiSau(daThem.getLast());
        }
        return daThem;
    }

    @Test
    void UT_246_gomLo_du100DongHoacHetChuKy() throws Exception {
        CsdlGia csdl = new CsdlGia();
        NhatKyThaoTacService service = csdl.taoService(Duration.ofSeconds(2), 10_000);

        ghiSau(service, 100);
        await().atMost(Duration.ofSeconds(1)).until(() -> csdl.daGhi.size() == 100);
        ghiSau(service, 1);
        Thread.sleep(500);
        assertThat(csdl.daGhi).hasSize(100);
        await().atMost(Duration.ofSeconds(3)).until(() -> csdl.daGhi.size() == 101);
        Thread.sleep(2500);
        assertThat(csdl.soLanGoi).hasValue(2);
        service.dongLai();
    }

    @Test
    void UT_247_csdlLoi_thuLaiKhongMatKhongTrung(CapturedOutput output) throws Exception {
        CsdlGia csdl = new CsdlGia();
        csdl.soLanLoi = 2;
        NhatKyThaoTacService service = csdl.taoService(Duration.ofMillis(200), 10_000);

        List<DongNhatKy> daThem = ghiSau(service, 3);
        await().atMost(Duration.ofSeconds(5)).until(() -> csdl.daGhi.size() == 3);
        assertThat(csdl.daGhi).extracting(d -> d.getValue("id"))
                .containsExactlyElementsOf(daThem.stream().map(d -> (Object) d.id()).toList());
        assertThat(csdl.daGhi.getFirst().getValue("thoiDiem"))
                .isEqualTo(java.sql.Timestamp.from(daThem.getFirst().thoiDiem()));
        assertThat(output.getAll().lines().filter(l -> l.contains("audit.write.failed size=3"))).hasSize(2);
        service.dongLai();
    }

    @Test
    void UT_248_hangChoDay_boDongVaLogMotLan(CapturedOutput output) throws Exception {
        CsdlGia csdl = new CsdlGia();
        csdl.soLanLoi = Integer.MAX_VALUE;
        NhatKyThaoTacService service = csdl.taoService(Duration.ofMillis(200), 10);

        ghiSau(service, 1);
        await().atMost(Duration.ofSeconds(2)).until(() -> csdl.soLanGoi.get() > 0);
        ghiSau(service, 15);
        assertThat(output.getAll().lines().filter(l -> l.contains("audit.queue.full capacity=10"))).hasSize(1);
        csdl.soLanLoi = 0;
        await().atMost(Duration.ofSeconds(3)).until(() -> csdl.daGhi.size() == 11);
        await().atMost(Duration.ofSeconds(1)).until(() -> output.getAll().contains("audit.dropped count=5"));
        service.dongLai();
    }

    @Test
    void UT_249_tatUngDung_ghiNotHoacBaoMat(CapturedOutput output) throws Exception {
        CsdlGia tot = new CsdlGia();
        NhatKyThaoTacService service = tot.taoService(Duration.ofSeconds(30), 10_000);
        ghiSau(service, 250);
        service.dongLai();
        assertThat(tot.daGhi).hasSize(250);

        CsdlGia hong = new CsdlGia();
        hong.soLanLoi = Integer.MAX_VALUE;
        NhatKyThaoTacService serviceHong = hong.taoService(Duration.ofSeconds(30), 10_000);
        ghiSau(serviceHong, 250);
        long batDau = System.nanoTime();
        serviceHong.dongLai();
        assertThat(Duration.ofNanos(System.nanoTime() - batDau)).isLessThan(Duration.ofSeconds(10));
        assertThat(output.getAll()).contains("audit.lost count=250");
    }

    @Test
    void UT_249_tatUngDung_csdlTreo_baoDungSoDongMat(CapturedOutput output) throws Exception {
        CsdlGia csdl = new CsdlGia();
        csdl.treoTuLanHai = true;
        NhatKyThaoTacService service = csdl.taoService(Duration.ofSeconds(30), 10_000);
        ghiSau(service, 100);
        await().atMost(Duration.ofSeconds(2)).until(() -> csdl.soLanGoi.get() == 1);
        ghiSau(service, 60);

        service.dongLai();

        assertThat(output.getAll()).contains("audit.lost count=60");
    }

    @Test
    void UT_252_loCoDuLieuSai_boLoVaGhiTiep(CapturedOutput output) throws Exception {
        CsdlGia csdl = new CsdlGia();
        NhatKyThaoTacService service = csdl.taoService(Duration.ofMillis(200), 10_000);

        service.ghiSau(dong("x".repeat(101)));
        await().atMost(Duration.ofSeconds(2)).until(() -> output.getAll().contains("audit.batch.invalid size=1"));
        ghiSau(service, 1);
        await().atMost(Duration.ofSeconds(2)).until(() -> csdl.daGhi.size() == 1);
        service.dongLai();
    }
}
