/* Trạng thái tài khoản (TBL-001.TRANG_THAI, F-OFF-014): người dân đăng ký mới phải được cán bộ duyệt. */
package vn.tthc.citizen.domain;

public enum NguoiDungStatus {
    PENDING, ACTIVE, REJECTED
}
