/* Gọi API-OFF-036..040: quản trị tài khoản cán bộ. */
import { api } from "./api";
import type { KetQuaTrang, TaiKhoanCanBo } from "./types";

const GOC = "/api/tai-khoan-can-bo";
const gui = (duongDan: string, than?: object) =>
  api<void>(duongDan, { method: "POST", ...(than && { body: JSON.stringify(than) }) });

export const layDanhSachCanBo = (trang: number) => api<KetQuaTrang<TaiKhoanCanBo>>(`${GOC}?trang=${trang}`);
export const taoCanBo = (than: { tenDangNhap: string; hoTen: string; donVi: string; matKhau: string }) =>
  gui(GOC, than);
export const khoaCanBo = (id: string) => gui(`${GOC}/${id}/khoa`);
export const moKhoaCanBo = (id: string) => gui(`${GOC}/${id}/mo-khoa`);
export const datLaiMatKhauCanBo = (id: string, matKhau: string) => gui(`${GOC}/${id}/dat-lai-mat-khau`, { matKhau });
