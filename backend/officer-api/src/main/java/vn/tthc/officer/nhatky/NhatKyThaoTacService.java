/** Ghi nhật ký thao tác (F-CM-007): cùng giao dịch, hoặc qua hàng chờ rồi ghi theo lô. */
package vn.tthc.officer.nhatky;

import jakarta.annotation.PreDestroy;
import java.sql.Timestamp;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class NhatKyThaoTacService {

    private static final Logger log = LoggerFactory.getLogger(NhatKyThaoTacService.class);
    private static final int KICH_THUOC_LO = 100;
    private static final long THOI_GIAN_TAT = TimeUnit.SECONDS.toNanos(10);
    private static final long NHIP = TimeUnit.MILLISECONDS.toNanos(100);
    private static final String SQL_CHEN = """
            INSERT INTO NHAT_KY_THAO_TAC (ID, THOI_DIEM, THAO_TAC, ID_NGUOI_THUC_HIEN, LOAI_DOI_TUONG, ID_DOI_TUONG, CHI_TIET, DIA_CHI_IP)
            VALUES (:id, :thoiDiem, :thaoTac, :idNguoiThucHien, :loaiDoiTuong, :idDoiTuong, :chiTiet, :diaChiIp)
            ON CONFLICT (ID) DO NOTHING""";

    private final NamedParameterJdbcTemplate jdbc;
    private final TransactionTemplate giaoDich;
    private final long chuKy;
    private final int sucChua;
    private final BlockingQueue<DongNhatKy> hangCho;
    private final AtomicInteger soBiBo = new AtomicInteger();
    private final Thread luongGhi;
    private volatile boolean dangTat;
    private volatile int soDangGiu;

    @Autowired
    public NhatKyThaoTacService(NamedParameterJdbcTemplate jdbc, PlatformTransactionManager quanLyGiaoDich) {
        this(jdbc, quanLyGiaoDich, Duration.ofSeconds(5), 10_000);
    }

    NhatKyThaoTacService(NamedParameterJdbcTemplate jdbc, PlatformTransactionManager quanLyGiaoDich,
                         Duration chuKy, int sucChua) {
        this.jdbc = jdbc;
        this.giaoDich = new TransactionTemplate(quanLyGiaoDich);
        this.giaoDich.setTimeout(5);
        this.chuKy = chuKy.toNanos();
        this.sucChua = sucChua;
        this.hangCho = new LinkedBlockingQueue<>(sucChua);
        this.luongGhi = Thread.ofPlatform().name("nhat-ky").daemon().start(this::chay);
    }

    /** DD bước 2, 3: chèn trong giao dịch của thao tác; lỗi thì cả thao tác rollback. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void ghiNgay(List<DongNhatKy> danhSach) {
        if (!danhSach.isEmpty()) chen(danhSach);
    }

    /** DD bước 5: không chờ, không ném lỗi. */
    public void ghiSau(DongNhatKy dong) {
        // Chỉ log dòng bị bỏ đầu tiên để log không bị ngập.
        if (!hangCho.offer(dong) && soBiBo.getAndIncrement() == 0) {
            log.error("audit.queue.full capacity={}", sucChua);
        }
    }

    /** DD bước 7. */
    @PreDestroy
    void dongLai() throws InterruptedException {
        dangTat = true;
        if (!luongGhi.join(Duration.ofNanos(THOI_GIAN_TAT))) {
            log.error("audit.lost count={}", hangCho.size() + soDangGiu);
        }
    }

    private void chay() {
        List<DongNhatKy> lo = new ArrayList<>(KICH_THUOC_LO);
        while (!dangTat) {
            if (lo.isEmpty()) gom(lo);
            if (!lo.isEmpty() && !dangTat && !ghiLo(lo)) cho(chuKy);
        }
        ghiNot(lo);
    }

    // DD 6.1: đủ 100 dòng hoặc hết chu kỳ; chờ từng nhịp ngắn để tắt được mà không phải ngắt luồng đang ghi.
    private void gom(List<DongNhatKy> lo) {
        long han = System.nanoTime() + chuKy;
        while (lo.size() < KICH_THUOC_LO && !dangTat) {
            long conLai = han - System.nanoTime();
            if (conLai <= 0) return;
            try {
                DongNhatKy dong = hangCho.poll(Math.min(conLai, NHIP), TimeUnit.NANOSECONDS);
                if (dong != null) {
                    lo.add(dong);
                    soDangGiu = lo.size();
                }
            } catch (InterruptedException e) {
                dangTat = true;
            }
        }
    }

    private void cho(long thoiGian) {
        long han = System.nanoTime() + thoiGian;
        while (!dangTat && System.nanoTime() < han) {
            try {
                TimeUnit.NANOSECONDS.sleep(NHIP);
            } catch (InterruptedException e) {
                dangTat = true;
            }
        }
    }

    /** Trả false khi cần giữ lô để ghi lại (DD 6.4). */
    private boolean ghiLo(List<DongNhatKy> lo) {
        try {
            giaoDich.executeWithoutResult(trangThai -> chen(lo));
            int boQua = soBiBo.getAndSet(0);
            if (boQua > 0) log.error("audit.dropped count={}", boQua);
        } catch (DataIntegrityViolationException e) {
            // Dữ liệu sai ghi lại vẫn sai, giữ lại sẽ chặn mọi dòng phía sau.
            log.error("audit.batch.invalid size={}", lo.size(), e);
        } catch (RuntimeException e) {
            log.error("audit.write.failed size={}", lo.size(), e);
            return false;
        }
        lo.clear();
        soDangGiu = 0;
        return true;
    }

    private void ghiNot(List<DongNhatKy> lo) {
        long han = System.nanoTime() + THOI_GIAN_TAT;
        hangCho.drainTo(lo, KICH_THUOC_LO - lo.size());
        soDangGiu = lo.size();
        while (!lo.isEmpty()) {
            if (System.nanoTime() >= han || !ghiLo(lo)) {
                log.error("audit.lost count={}", lo.size() + hangCho.size());
                return;
            }
            hangCho.drainTo(lo, KICH_THUOC_LO);
            soDangGiu = lo.size();
        }
    }

    private void chen(List<DongNhatKy> danhSach) {
        jdbc.batchUpdate(SQL_CHEN, danhSach.stream().map(d -> new MapSqlParameterSource()
                .addValue("id", d.id())
                .addValue("thoiDiem", Timestamp.from(d.thoiDiem()))
                .addValue("thaoTac", d.thaoTac().name())
                .addValue("idNguoiThucHien", d.idNguoiThucHien())
                .addValue("loaiDoiTuong", d.loaiDoiTuong())
                .addValue("idDoiTuong", d.idDoiTuong())
                .addValue("chiTiet", d.chiTiet())
                .addValue("diaChiIp", d.diaChiIp())).toArray(SqlParameterSource[]::new));
    }
}
