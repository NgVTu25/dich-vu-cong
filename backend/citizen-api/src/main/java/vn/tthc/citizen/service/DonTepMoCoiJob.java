/* Dọn tệp mồ côi trên kho (F-CM-001, BAT-CM-002): tệp quá 2 giờ mà không còn dòng nào trong TEP_HO_SO. */
package vn.tthc.citizen.service;

import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import vn.tthc.citizen.repo.HoSoRepository;
import vn.tthc.citizen.repo.TepHoSoRepository;

@Component
@Profile("!test") // CSDL test rỗng còn kho mặc định có thể là kho local đang dùng
public class DonTepMoCoiJob {

    private static final Logger log = LoggerFactory.getLogger(DonTepMoCoiJob.class);
    private static final Duration THOI_HAN = Duration.ofHours(2);

    private final LuuTruS3Service luuTruS3Service;
    private final TepHoSoRepository tepHoSoRepository;
    private final HoSoRepository hoSoRepository;
    private final Clock clock;

    public DonTepMoCoiJob(LuuTruS3Service luuTruS3Service, TepHoSoRepository tepHoSoRepository,
                          HoSoRepository hoSoRepository, Clock clock) {
        this.luuTruS3Service = luuTruS3Service;
        this.tepHoSoRepository = tepHoSoRepository;
        this.hoSoRepository = hoSoRepository;
        this.clock = clock;
    }

    @Scheduled(fixedRate = 1, timeUnit = TimeUnit.HOURS)
    public void chay() {
        try {
            // Đọc kho trước, CSDL sau: tệp vừa lưu xong giữa hai lần đọc không bị coi là mồ côi.
            List<String> khoaTrenKho = luuTruS3Service.layKhoaGhiTruoc(clock.instant().minus(THOI_HAN));
            // shortcut: đọc mọi khóa vào bộ nhớ, khi quá khoảng 100.000 tệp thì đối chiếu theo từng trang
            Set<String> khoaDaLuu = tepHoSoRepository.layMoiKhoaLuuTru();
            List<String> khoaMoCoi = khoaTrenKho.stream()
                    .filter(khoa -> !khoaDaLuu.contains(khoa) && thuocHoSoCoThat(khoa)).toList();
            khoaMoCoi.forEach(luuTruS3Service::xoa);
            if (!khoaMoCoi.isEmpty()) log.info("document.orphans.deleted count={}", khoaMoCoi.size());
        } catch (RuntimeException e) {
            log.error("document.orphans.failed", e);
        }
    }

    /** Hồ sơ không bao giờ bị xóa, nên hồ sơ lạ nghĩa là kho và CSDL không cùng môi trường: phải giữ tệp. */
    private boolean thuocHoSoCoThat(String khoa) { return hoSoRepository.existsById(UUID.fromString(khoa.split("/")[1])); }
}
