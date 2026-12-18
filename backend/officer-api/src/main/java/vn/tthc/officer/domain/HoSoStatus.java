/* Trạng thái hồ sơ (TBL-002.TRANG_THAI). Cán bộ không bao giờ thấy DRAFT. */
package vn.tthc.officer.domain;

public enum HoSoStatus {
    DRAFT, SUBMITTED, IN_REVIEW, NEED_SUPPLEMENT, APPROVED, REJECTED
}
