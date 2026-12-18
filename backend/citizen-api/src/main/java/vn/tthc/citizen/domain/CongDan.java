/*
 * TBL-007 – bản ghi dữ liệu dân cư (giả lập CSDL QG về dân cư). Chỉ đọc, nạp bằng migration (QA-32); giá trị đọc
 * theo tên cột phục vụ điền sẵn (DD-API-CIT-010).
 */
package vn.tthc.citizen.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Locale;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

@Entity
@Immutable
@Table(name = "CONG_DAN")
public class CongDan {

    @Id
    @Column(name = "SO_CCCD")
    private String citizenId;

    @Column(name = "HO_TEN") private String fullName;
    @Column(name = "NGAY_SINH") private LocalDate dateOfBirth;
    @Column(name = "GIOI_TINH") private String gender;
    @Column(name = "QUOC_TICH") private String nationality;
    @Column(name = "DAN_TOC") private String ethnicity;
    @Column(name = "QUE_QUAN") private String placeOfOrigin;
    @Column(name = "MA_TINH_THUONG_TRU") private Integer permanentProvinceCode;
    @Column(name = "TEN_TINH_THUONG_TRU") private String permanentProvinceName;
    @Column(name = "MA_XA_THUONG_TRU") private Integer permanentWardCode;
    @Column(name = "TEN_XA_THUONG_TRU") private String permanentWardName;
    @Column(name = "DIA_CHI_THUONG_TRU") private String permanentAddressDetail;
    @Column(name = "MA_TINH_HIEN_TAI") private Integer currentProvinceCode;
    @Column(name = "TEN_TINH_HIEN_TAI") private String currentProvinceName;
    @Column(name = "MA_XA_HIEN_TAI") private Integer currentWardCode;
    @Column(name = "TEN_XA_HIEN_TAI") private String currentWardName;
    @Column(name = "DIA_CHI_HIEN_TAI") private String currentAddressDetail;
    @Column(name = "NGAY_CAP_CCCD") private LocalDate idIssueDate;
    @Column(name = "NOI_CAP_CCCD") private String idIssuePlace;
    @Column(name = "SO_DIEN_THOAI") private String phone;
    @Column(name = "EMAIL") private String email;
    @Column(name = "NGAY_TAO") private Instant createdAt;
    @Column(name = "NGUOI_TAO") private UUID createdBy;
    @Column(name = "NGAY_SUA") private Instant updatedAt;
    @Column(name = "NGUOI_SUA") private UUID updatedBy;

    protected CongDan() {
    }

    public Object column(String name) {
        return switch (name.toUpperCase(Locale.ROOT)) {
            case "SO_CCCD" -> citizenId;
            case "HO_TEN" -> fullName;
            case "NGAY_SINH" -> dateOfBirth;
            case "GIOI_TINH" -> gender;
            case "QUOC_TICH" -> nationality;
            case "DAN_TOC" -> ethnicity;
            case "QUE_QUAN" -> placeOfOrigin;
            case "MA_TINH_THUONG_TRU" -> permanentProvinceCode;
            case "TEN_TINH_THUONG_TRU" -> permanentProvinceName;
            case "MA_XA_THUONG_TRU" -> permanentWardCode;
            case "TEN_XA_THUONG_TRU" -> permanentWardName;
            case "DIA_CHI_THUONG_TRU" -> permanentAddressDetail;
            case "MA_TINH_HIEN_TAI" -> currentProvinceCode;
            case "TEN_TINH_HIEN_TAI" -> currentProvinceName;
            case "MA_XA_HIEN_TAI" -> currentWardCode;
            case "TEN_XA_HIEN_TAI" -> currentWardName;
            case "DIA_CHI_HIEN_TAI" -> currentAddressDetail;
            case "NGAY_CAP_CCCD" -> idIssueDate;
            case "NOI_CAP_CCCD" -> idIssuePlace;
            case "SO_DIEN_THOAI" -> phone;
            case "EMAIL" -> email;
            case "DIA_CHI_THUONG_TRU_DAY_DU" -> join(permanentAddressDetail, permanentWardName, permanentProvinceName);
            case "DIA_CHI_HIEN_TAI_DAY_DU" -> join(currentAddressDetail, currentWardName, currentProvinceName);
            default -> throw new IllegalStateException("Cột không có trong CONG_DAN: " + name);
        };
    }

    public static String join(String... parts) {
        StringBuilder sb = new StringBuilder();
        for (String p : parts) {
            if (p != null && !p.isBlank()) {
                if (!sb.isEmpty()) sb.append(", ");
                sb.append(p.trim());
            }
        }
        return sb.isEmpty() ? null : sb.toString();
    }

    public String getCitizenId() { return citizenId; }
    public String getFullName() { return fullName; }
}
