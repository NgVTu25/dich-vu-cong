/* Gọi API phiên bản biểu mẫu (API-OFF-016..019), chỉ ADMIN. */
import { api, ApiError } from "./api";
import { msg } from "./messages";
import type { BieuMauJson, PhienBanChiTiet, ThuTucBieuMau, TrangThaiPhienBan } from "./types";

export const NHAN_TRANG_THAI_PHIEN_BAN: Record<TrangThaiPhienBan, string> = {
  DRAFT: "Bản nháp",
  ACTIVE: "Đang áp dụng",
  ARCHIVED: "Lưu trữ",
};

const duongDan = (maThuTuc: string) => `/api/thu-tuc/${encodeURIComponent(maThuTuc)}/phien-ban`;

export function layDanhSachBieuMau() {
  return api<ThuTucBieuMau[]>("/api/thu-tuc");
}

export function layPhienBan(maThuTuc: string, phienBan: number | string) {
  return api<PhienBanChiTiet>(`${duongDan(maThuTuc)}/${encodeURIComponent(phienBan)}`);
}

export function luuPhienBan(maThuTuc: string, bieuMau: BieuMauJson) {
  return api<{ phienBan: number }>(duongDan(maThuTuc), { method: "POST", body: JSON.stringify({ bieuMau }) });
}

export function kichHoatPhienBan(maThuTuc: string, phienBan: number) {
  return api<void>(`${duongDan(maThuTuc)}/${phienBan}/kich-hoat`, { method: "POST" });
}

export function xoaBanNhap(maThuTuc: string, phienBan: number) {
  return api<void>(`${duongDan(maThuTuc)}/${phienBan}`, { method: "DELETE" });
}

/** 403 và 5xx không có message của BE nên web tự chọn thông báo. */
export function thongBaoLoi(e: unknown) {
  if (!(e instanceof ApiError) || e.message === `Lỗi ${e.status}`) {
    return msg(e instanceof ApiError && e.status === 403 ? "MSG-E027" : "MSG-E999");
  }
  return e.message;
}
