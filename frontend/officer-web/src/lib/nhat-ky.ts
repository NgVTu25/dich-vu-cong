/* Gọi API-OFF-020 và nhãn hiển thị của nhật ký thao tác. */
import { api } from "./api";
import type { KetQuaTrang, NhatKy, ThaoTac } from "./types";

export type BoLocNhatKy = { nguoi: string; thaoTac: ThaoTac | ""; tuNgay: string; denNgay: string };

export const NHAN_THAO_TAC: Record<ThaoTac, string> = {
  LOGIN_SUCCESS: "Đăng nhập",
  LOGIN_FAILED: "Đăng nhập sai",
  LOGIN_BLOCKED: "Đăng nhập bị chặn",
  PASSWORD_CHANGE: "Đổi mật khẩu",
  PROFILE_UPDATE: "Sửa thông tin cá nhân",
  ACCOUNT_APPROVE: "Duyệt tài khoản",
  ACCOUNT_REJECT: "Từ chối tài khoản",
  ACCOUNT_AUTO_REJECT: "Tự động từ chối tài khoản",
  APPLICATION_VIEW: "Xem hồ sơ",
  ACCOUNT_VIEW: "Xem tài khoản",
  DOCUMENT_DOWNLOAD: "Tải tệp",
  APPLICATION_DELETE: "Xóa hồ sơ nháp",
  APPLICATION_LIST: "Xem danh sách hồ sơ",
  ACCOUNT_LIST: "Xem danh sách tài khoản",
  DOCUMENT_UPLOAD: "Tải tệp lên",
  DOCUMENT_DELETE: "Xóa tệp",
  FORM_SAVE: "Lưu nháp biểu mẫu",
  FORM_ACTIVATE: "Kích hoạt biểu mẫu",
  FORM_DELETE: "Xóa nháp biểu mẫu",
  ACCOUNT_CREATE: "Tạo tài khoản cán bộ",
  ACCOUNT_LOCK: "Khóa tài khoản",
  ACCOUNT_UNLOCK: "Mở khóa tài khoản",
  PASSWORD_RESET: "Đặt lại mật khẩu",
};

const NHAN_CHI_TIET: Record<string, string> = {
  PENDING: "Chờ duyệt",
  REJECTED: "Đã từ chối",
  WRONG_ROLE: "Sai phân hệ",
  LOCKED: "Tài khoản đang bị khóa",
  DOI_CHIEU: "Đối chiếu dân cư",
  email: "Email",
  soDienThoai: "Số điện thoại",
  tuKhoa: "Có từ khóa tìm kiếm",
};

export function nhanChiTiet({ thaoTac, chiTiet }: NhatKy): string {
  if (!chiTiet) return "—";
  if (["DOCUMENT_DOWNLOAD", "DOCUMENT_UPLOAD", "DOCUMENT_DELETE"].includes(thaoTac)) return `Tệp ${chiTiet}`;
  return chiTiet.split(",").map((ma) => NHAN_CHI_TIET[ma] ?? ma).join(", ");
}

export function layNhatKy(boLoc: BoLocNhatKy, trang: number): Promise<KetQuaTrang<NhatKy>> {
  const thamSo = new URLSearchParams(Object.entries(boLoc).filter(([, giaTri]) => giaTri));
  thamSo.set("trang", String(trang));
  return api(`/api/nhat-ky?${thamSo}`);
}
