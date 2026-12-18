/* TBL-001 – tài khoản người dùng (người dân, cán bộ, quản trị). Mật khẩu chỉ lưu dạng băm BCrypt. */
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
@Table(name = "NGUOI_DUNG")
public class NguoiDung {

    @Id
    @Column(name = "ID")
    private UUID id = UUID.randomUUID();

    @Column(name = "TEN_DANG_NHAP", nullable = false, unique = true, length = 64)
    private String username;

    @Column(name = "MAT_KHAU_BAM", nullable = false)
    private String passwordHash;

    @Column(name = "HO_TEN", nullable = false)
    private String fullName;

    @Enumerated(EnumType.STRING)
    @Column(name = "VAI_TRO", nullable = false)
    private VaiTro role;

    @Column(name = "SO_CCCD", length = 12)
    private String citizenId;

    @Column(name = "EMAIL")
    private String email;

    @Column(name = "SO_DIEN_THOAI")
    private String phone;

    @Column(name = "DON_VI")
    private String agency;

    @Column(name = "MA_TINH")
    private Integer provinceCode;

    @Column(name = "TEN_TINH")
    private String provinceName;

    @Column(name = "MA_XA")
    private Integer wardCode;

    @Column(name = "TEN_XA")
    private String wardName;

    @Column(name = "DIA_CHI_CHI_TIET")
    private String addressDetail;

    @Enumerated(EnumType.STRING)
    @Column(name = "TRANG_THAI", nullable = false)
    private NguoiDungStatus status = NguoiDungStatus.ACTIVE;

    @Column(name = "ID_NGUOI_DUYET")
    private UUID reviewedBy;

    @Column(name = "NGAY_DUYET")
    private Instant reviewedAt;

    @Column(name = "GHI_CHU_DUYET")
    private String reviewNote;

    @Column(name = "NGAY_TAO", nullable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "NGUOI_TAO", nullable = false)
    private UUID createdBy;

    @Column(name = "NGAY_SUA", nullable = false)
    private Instant updatedAt = createdAt;

    @Column(name = "NGUOI_SUA", nullable = false)
    private UUID updatedBy;

    protected NguoiDung() {
    }

    public NguoiDung(String username, String passwordHash, String fullName, VaiTro role) {
        this.username = username;
        this.passwordHash = passwordHash;
        this.fullName = fullName;
        this.role = role;
    }

    public Object column(String name) {
        return switch (name.toUpperCase(java.util.Locale.ROOT)) {
            case "SO_CCCD" -> citizenId;
            case "HO_TEN" -> fullName;
            case "SO_DIEN_THOAI" -> phone;
            case "EMAIL" -> email;
            case "MA_TINH" -> provinceCode;
            case "TEN_TINH" -> provinceName;
            case "MA_XA" -> wardCode;
            case "TEN_XA" -> wardName;
            case "DIA_CHI_CHI_TIET" -> addressDetail;
            default -> throw new IllegalStateException("Cột không có trong NGUOI_DUNG: " + name);
        };
    }

    public UUID getId() { return id; }
    public String getUsername() { return username; }
    public String getPasswordHash() { return passwordHash; }
    public String getFullName() { return fullName; }
    public VaiTro getRole() { return role; }
    public String getCitizenId() { return citizenId; }
    public String getEmail() { return email; }
    public String getPhone() { return phone; }
    public String getAgency() { return agency; }
    public Integer getProvinceCode() { return provinceCode; }
    public String getProvinceName() { return provinceName; }
    public Integer getWardCode() { return wardCode; }
    public String getWardName() { return wardName; }
    public String getAddressDetail() { return addressDetail; }
    public NguoiDungStatus getStatus() { return status; }
    public UUID getReviewedBy() { return reviewedBy; }
    public Instant getReviewedAt() { return reviewedAt; }
    public String getReviewNote() { return reviewNote; }
    public Instant getCreatedAt() { return createdAt; }
    public UUID getCreatedBy() { return createdBy; }
    public Instant getUpdatedAt() { return updatedAt; }
    public UUID getUpdatedBy() { return updatedBy; }

    public void setCitizenId(String citizenId) { this.citizenId = citizenId; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
    public void setEmail(String email) { this.email = email; }
    public void setPhone(String phone) { this.phone = phone; }
    public void setAgency(String agency) { this.agency = agency; }
    public void setStatus(NguoiDungStatus status) { this.status = status; }

    public void setAddress(Integer provinceCode, String provinceName, Integer wardCode, String wardName,
                           String addressDetail) {
        this.provinceCode = provinceCode;
        this.provinceName = provinceName;
        this.wardCode = wardCode;
        this.wardName = wardName;
        this.addressDetail = addressDetail;
    }

    public void setAuditUser(UUID userId) {
        this.createdBy = userId;
        this.updatedBy = userId;
    }

    public void markUpdated(UUID userId, Instant at) {
        this.updatedBy = userId;
        this.updatedAt = at;
    }
}
