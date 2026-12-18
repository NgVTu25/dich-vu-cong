/*
 * TBL-003 – siêu dữ liệu một tệp đính kèm. Nội dung nằm trên SeaweedFS (S3) với khóa applications/{hồ sơ}/{id
 * tệp}.{đuôi}; tên gốc chỉ để hiển thị.
 */
package vn.tthc.citizen.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "TEP_HO_SO")
public class TepHoSo {

    @Id
    @Column(name = "ID")
    private UUID id = UUID.randomUUID();

    @Column(name = "ID_HO_SO", nullable = false)
    private UUID applicationId;

    @Column(name = "MA_GIAY_TO", nullable = false, length = 50)
    private String docCode;

    @Column(name = "TEN_TEP", nullable = false)
    private String fileName;

    @Column(name = "LOAI_TEP", nullable = false, length = 100)
    private String contentType;

    @Column(name = "DUNG_LUONG", nullable = false)
    private long sizeBytes;

    @Column(name = "KHOA_LUU_TRU", nullable = false, length = 500)
    private String storageKey;

    @Column(name = "ID_NGUOI_TAI", nullable = false)
    private UUID uploadedBy;

    @Column(name = "NGAY_TAI", nullable = false)
    private Instant uploadedAt;

    @Column(name = "NGAY_TAO", nullable = false)
    private Instant createdAt;

    @Column(name = "NGUOI_TAO", nullable = false)
    private UUID createdBy;

    @Column(name = "NGAY_SUA", nullable = false)
    private Instant updatedAt;

    @Column(name = "NGUOI_SUA", nullable = false)
    private UUID updatedBy;

    protected TepHoSo() {
    }

    public static TepHoSo create(UUID applicationId, String docCode, String fileName, String contentType,
                                 String extension, long sizeBytes, UUID userId, Instant now) {
        TepHoSo d = new TepHoSo();
        d.applicationId = applicationId;
        d.docCode = docCode;
        d.fileName = fileName;
        d.contentType = contentType;
        d.sizeBytes = sizeBytes;
        d.storageKey = "applications/" + applicationId + "/" + d.id + "." + extension;
        d.uploadedBy = userId;
        d.uploadedAt = now;
        d.createdAt = now;
        d.createdBy = userId;
        d.updatedAt = now;
        d.updatedBy = userId;
        return d;
    }

    public UUID getId() { return id; }
    public UUID getApplicationId() { return applicationId; }
    public String getDocCode() { return docCode; }
    public String getFileName() { return fileName; }
    public String getContentType() { return contentType; }
    public long getSizeBytes() { return sizeBytes; }
    public String getStorageKey() { return storageKey; }
    public UUID getUploadedBy() { return uploadedBy; }
    public Instant getUploadedAt() { return uploadedAt; }
}
