/* Trạng thái hồ sơ cán bộ được thấy; không có DRAFT vì hồ sơ nháp là của riêng người dân. */
package vn.tthc.officer.domain;

public enum TrangThaiHoSo { SUBMITTED, IN_REVIEW, NEED_SUPPLEMENT, APPROVED, REJECTED }
