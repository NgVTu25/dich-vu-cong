/* Lập lịch BAT-CM-001 (DD-BAT-CM-001 bước 1, 2, 7, E). Tách khỏi service để @Transactional đi qua proxy. */
package vn.tthc.officer.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class HetHanHoGiaDinhJob {

    private static final Logger log = LoggerFactory.getLogger(HetHanHoGiaDinhJob.class);
    private static final ZoneId VN = ZoneId.of("Asia/Ho_Chi_Minh");

    private final HetHanHoGiaDinhService service;
    private final Clock clock;

    public HetHanHoGiaDinhJob(HetHanHoGiaDinhService service, Clock clock) {
        this.service = service;
        this.clock = clock;
    }

    @Scheduled(cron = "${tthc.batch.het-han-ho.cron:0 5 0 * * *}", zone = "Asia/Ho_Chi_Minh")
    public void chay() {
        LocalDate ngayChay = LocalDate.now(clock.withZone(VN));
        try {
            HetHanHoGiaDinhService.Result r = service.run(ngayChay);
            log.info("batch.het-han-ho ngayChay={} hoGiaDinh={} thanhVien={}", ngayChay, r.hoGiaDinh(), r.thanhVien());
        } catch (RuntimeException e) {
            log.error("batch.het-han-ho.failed ngayChay={}", ngayChay, e);
        }
    }
}
