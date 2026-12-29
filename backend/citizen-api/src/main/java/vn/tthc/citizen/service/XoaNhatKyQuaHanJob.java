/** BAT-CM-003: xóa nhật ký thao tác quá 1 năm, khi API khởi động và sau đó mỗi 24 giờ. */
package vn.tthc.citizen.service;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@Component
@Profile("!test")
public class XoaNhatKyQuaHanJob {

    private static final Logger log = LoggerFactory.getLogger(XoaNhatKyQuaHanJob.class);
    private static final ZoneId GIO_VN = ZoneId.of("Asia/Ho_Chi_Minh");

    private final NamedParameterJdbcTemplate jdbc;
    private final TransactionTemplate giaoDich;
    private final Clock clock;

    public XoaNhatKyQuaHanJob(NamedParameterJdbcTemplate jdbc, PlatformTransactionManager quanLyGiaoDich, Clock clock) {
        this.jdbc = jdbc;
        this.giaoDich = new TransactionTemplate(quanLyGiaoDich);
        this.giaoDich.setTimeout(30);
        this.clock = clock;
    }

    @Scheduled(fixedRate = 24, timeUnit = TimeUnit.HOURS)
    void chay() {
        Timestamp moc = Timestamp.from(ZonedDateTime.ofInstant(clock.instant(), GIO_VN).minusYears(1).toInstant());
        try {
            int soDong = giaoDich.execute(trangThai ->
                    jdbc.update("DELETE FROM NHAT_KY_THAO_TAC WHERE THOI_DIEM < :moc", Map.of("moc", moc)));
            if (soDong > 0) log.info("audit.expired.deleted count={}", soDong);
        } catch (RuntimeException e) {
            log.error("audit.expired.failed", e); // lượt sau làm lại
        }
    }
}
