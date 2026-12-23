/* Gọi REST API duyệt tài khoản người dân và nhãn trạng thái tài khoản. */
import { api } from "./api";
import type { KetQuaTrang, TaiKhoanChiTiet, TaiKhoanTomTat, TrangThaiNguoiDung } from "./types";

export const NHAN_TRANG_THAI: Record<TrangThaiNguoiDung, string> = {
  PENDING: "Chờ duyệt",
  ACTIVE: "Đã duyệt",
  REJECTED: "Đã từ chối",
};

export function layDanhSachTaiKhoan(trangThai: TrangThaiNguoiDung, trang: number) {
  const params = new URLSearchParams({ trangThai, trang: String(trang) });
  return api<KetQuaTrang<TaiKhoanTomTat>>(`/api/tai-khoan-cong-dan?${params}`);
}

export function layTaiKhoan(id: string) {
  return api<TaiKhoanChiTiet>(`/api/tai-khoan-cong-dan/${encodeURIComponent(id)}`);
}

export function xetDuyetTaiKhoan(id: string, quyetDinh: "APPROVE" | "REJECT", ghiChu?: string) {
  return api<TaiKhoanChiTiet>(`/api/tai-khoan-cong-dan/${encodeURIComponent(id)}/xet-duyet`, {
    method: "POST",
    body: JSON.stringify({ quyetDinh, ghiChu }),
  });
}
