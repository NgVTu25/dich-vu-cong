/*
 * Trạng thái hồ sơ (QA-03): DRAFT → SUBMITTED → IN_REVIEW → APPROVED / REJECTED, hoặc NEED_SUPPLEMENT rồi nộp bổ
 * sung. Phân hệ người dân chỉ chuyển DRAFT → SUBMITTED (F-CIT-006).
 */
package vn.tthc.citizen.domain;

public enum HoSoStatus {
    DRAFT,
    SUBMITTED,
    IN_REVIEW,
    NEED_SUPPLEMENT,
    APPROVED,
    REJECTED
}
