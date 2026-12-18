/* TBL-008 – Thủ tục hành chính, kèm cấu hình form.io và danh sách giấy tờ đính kèm. */
package vn.tthc.citizen.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "THU_TUC")
public class ThuTuc {

    @Id
    @Column(name = "ID")
    private UUID id = UUID.randomUUID();

    @Column(name = "MA_THU_TUC", nullable = false, unique = true, length = 50)
    private String code;

    @Column(name = "TEN_THU_TUC", nullable = false)
    private String name;

    @Column(name = "LINH_VUC", nullable = false)
    private String field;

    @Column(name = "CO_QUAN_GIAI_QUYET", nullable = false)
    private String agency;

    @Column(name = "SO_NGAY_XU_LY", nullable = false)
    private int processingDays;

    @Column(name = "LE_PHI")
    private String fee;

    @Column(name = "CAN_CU_PHAP_LY")
    private String legalBasis;

    @Column(name = "MO_TA")
    private String description;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "BIEU_MAU_JSON", nullable = false)
    private String formSchema;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "GIAY_TO_YEU_CAU", nullable = false)
    private String requiredDocuments;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "ANH_XA_DIEN_SAN")
    private String prefillMapping;

    @Column(name = "DANG_AP_DUNG", nullable = false)
    private boolean active = true;

    @Column(name = "PHIEN_BAN", nullable = false)
    private int version = 1;

    @Column(name = "NGAY_SUA", nullable = false)
    private Instant updatedAt = Instant.now();

    protected ThuTuc() {
    }

    public ThuTuc(String code, String name) {
        this.code = code;
        this.name = name;
    }

    public void updateForm(String formSchema, String requiredDocuments) {
        this.formSchema = formSchema;
        this.requiredDocuments = requiredDocuments;
        this.version++;
        this.updatedAt = Instant.now();
    }

    public UUID getId() { return id; }
    public String getCode() { return code; }
    public String getName() { return name; }
    public String getField() { return field; }
    public String getAgency() { return agency; }
    public int getProcessingDays() { return processingDays; }
    public String getFee() { return fee; }
    public String getLegalBasis() { return legalBasis; }
    public String getDescription() { return description; }
    public String getFormSchema() { return formSchema; }
    public String getRequiredDocuments() { return requiredDocuments; }
    public boolean isActive() { return active; }
    public String getPrefillMapping() { return prefillMapping; }
    public int getVersion() { return version; }
    public Instant getUpdatedAt() { return updatedAt; }

    public void setName(String name) { this.name = name; }
    public void setField(String field) { this.field = field; }
    public void setAgency(String agency) { this.agency = agency; }
    public void setProcessingDays(int processingDays) { this.processingDays = processingDays; }
    public void setFee(String fee) { this.fee = fee; }
    public void setLegalBasis(String legalBasis) { this.legalBasis = legalBasis; }
    public void setDescription(String description) { this.description = description; }
    public void setFormSchema(String formSchema) { this.formSchema = formSchema; }
    public void setRequiredDocuments(String requiredDocuments) { this.requiredDocuments = requiredDocuments; }
    public void setActive(boolean active) { this.active = active; }
}
