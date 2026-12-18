/* TBL-004 – lịch sử hồ sơ, chỉ thêm (append-only), mỗi thao tác một dòng. */
package vn.tthc.citizen.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "LICH_SU_HO_SO")
public class LichSuHoSo {

    public static final String CREATE = "CREATE";
    public static final String SUBMIT = "SUBMIT";

    @Id
    @Column(name = "ID")
    private UUID id = UUID.randomUUID();

    @Column(name = "ID_HO_SO", nullable = false)
    private UUID applicationId;

    @Column(name = "ID_NGUOI_THUC_HIEN", nullable = false)
    private UUID actorId;

    @Column(name = "THAO_TAC", nullable = false, length = 30)
    private String action;

    @Enumerated(EnumType.STRING)
    @Column(name = "TRANG_THAI_TRUOC", length = 30)
    private HoSoStatus fromStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "TRANG_THAI_SAU", nullable = false, length = 30)
    private HoSoStatus toStatus;

    @Column(name = "GHI_CHU")
    private String comment;

    @Column(name = "NGAY_TAO", nullable = false)
    private Instant createdAt;

    @Column(name = "NGUOI_TAO", nullable = false)
    private UUID createdBy;

    @Column(name = "NGAY_SUA", nullable = false)
    private Instant updatedAt;

    @Column(name = "NGUOI_SUA", nullable = false)
    private UUID updatedBy;

    protected LichSuHoSo() {
    }

    public static LichSuHoSo of(UUID applicationId, UUID actorId, String action,
                                HoSoStatus from, HoSoStatus to, Instant now) {
        LichSuHoSo e = new LichSuHoSo();
        e.applicationId = applicationId;
        e.actorId = actorId;
        e.action = action;
        e.fromStatus = from;
        e.toStatus = to;
        e.createdAt = now;
        e.createdBy = actorId;
        e.updatedAt = now;
        e.updatedBy = actorId;
        return e;
    }

    public UUID getId() { return id; }
    public UUID getApplicationId() { return applicationId; }
    public UUID getActorId() { return actorId; }
    public String getAction() { return action; }
    public HoSoStatus getFromStatus() { return fromStatus; }
    public HoSoStatus getToStatus() { return toStatus; }
    public String getComment() { return comment; }
    public Instant getCreatedAt() { return createdAt; }
}
