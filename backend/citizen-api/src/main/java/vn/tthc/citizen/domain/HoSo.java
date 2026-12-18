/*
 * TBL-002 – hồ sơ: một lần nộp thủ tục của người dân, kể cả bản nháp (mã hồ sơ null khi còn nháp). Không ghi log
 * formData vì chứa dữ liệu cá nhân.
 */
package vn.tthc.citizen.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "HO_SO")
public class HoSo {

    @Id
    @Column(name = "ID")
    private UUID id = UUID.randomUUID();

    @Column(name = "MA_HO_SO", length = 30, unique = true)
    private String code;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ID_THU_TUC", nullable = false)
    private ThuTuc procedure;

    @Column(name = "ID_NGUOI_NOP", nullable = false)
    private UUID applicantId;

    @Column(name = "ID_CAN_BO")
    private UUID assigneeId;

    @Enumerated(EnumType.STRING)
    @Column(name = "TRANG_THAI", nullable = false, length = 30)
    private HoSoStatus status;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "DU_LIEU_TO_KHAI", nullable = false)
    private String formData;

    @Column(name = "GHI_CHU_CAN_BO")
    private String officerNote;

    @Column(name = "NGAY_NOP")
    private Instant submittedAt;

    @Column(name = "HAN_GIAI_QUYET")
    private LocalDate dueDate;

    @Column(name = "PHIEN_BAN_BIEU_MAU", nullable = false)
    private int formVersion;

    @Column(name = "NGAY_TAO", nullable = false)
    private Instant createdAt;

    @Column(name = "NGUOI_TAO", nullable = false)
    private UUID createdBy;

    @Column(name = "NGAY_SUA", nullable = false)
    private Instant updatedAt;

    @Column(name = "NGUOI_SUA", nullable = false)
    private UUID updatedBy;

    protected HoSo() {
    }

    public static HoSo draft(ThuTuc procedure, UUID applicantId, String formData, Instant now) {
        HoSo a = new HoSo();
        a.procedure = procedure;
        a.applicantId = applicantId;
        a.status = HoSoStatus.DRAFT;
        a.formData = formData;
        a.formVersion = procedure.getVersion();
        a.createdAt = now;
        a.createdBy = applicantId;
        a.updatedAt = now;
        a.updatedBy = applicantId;
        return a;
    }

    public void updateFormData(String formData, UUID userId, Instant now) {
        this.formData = formData;
        touch(userId, now);
    }

    public void submit(String code, LocalDate dueDate, UUID userId, Instant now) {
        this.code = code;
        this.status = HoSoStatus.SUBMITTED;
        this.submittedAt = now;
        this.dueDate = dueDate;
        touch(userId, now);
    }

    public void touch(UUID userId, Instant now) {
        this.updatedAt = now;
        this.updatedBy = userId;
    }

    public UUID getId() { return id; }
    public String getCode() { return code; }
    public ThuTuc getProcedure() { return procedure; }
    public UUID getApplicantId() { return applicantId; }
    public UUID getAssigneeId() { return assigneeId; }
    public HoSoStatus getStatus() { return status; }
    public String getFormData() { return formData; }
    public String getOfficerNote() { return officerNote; }
    public Instant getSubmittedAt() { return submittedAt; }
    public LocalDate getDueDate() { return dueDate; }
    public int getFormVersion() { return formVersion; }
    public Instant getCreatedAt() { return createdAt; }
    public UUID getCreatedBy() { return createdBy; }
    public Instant getUpdatedAt() { return updatedAt; }
    public UUID getUpdatedBy() { return updatedBy; }
}
