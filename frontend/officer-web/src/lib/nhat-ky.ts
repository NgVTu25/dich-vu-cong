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
  LOCKED: "Đã khóa",
  WRONG_ROLE: "Sai phân hệ",
  email: "Email",
  soDienThoai: "Số điện thoại",
};

export function nhanChiTiet({ thaoTac, chiTiet }: NhatKy): string {
  if (!chiTiet) return "—";
  if (thaoTac === "DOCUMENT_DOWNLOAD") return `Tệp ${chiTiet}`;
  return chiTiet
    .split(",")
    .map((ma) => NHAN_CHI_TIET[ma] ?? ma)
    .join(", ");
}

export function layNhatKy(boLoc: BoLocNhatKy, trang: number): Promise<KetQuaTrang<NhatKy>> {
  const thamSo = new URLSearchParams(Object.entries(boLoc).filter(([, giaTri]) => giaTri));
  thamSo.set("trang", String(trang));
  return api(`/api/nhat-ky?${thamSo}`);
}
