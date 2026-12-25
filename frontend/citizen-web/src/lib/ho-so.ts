/* Gọi REST API hồ sơ của người dân (API-CIT-002..009). */
import { api, apiBlob } from "./api";
import type { DuLieuToKhai, HoSoChiTiet, HoSoTomTat, KetQuaTrang, ThongTinTep } from "./types";

const duongDan = (id: string) => `/api/ho-so/${encodeURIComponent(id)}`;

export const layHoSo = (id: string) => api<HoSoChiTiet>(duongDan(id));

/** Bản nháp mới nhất của thủ tục, null khi chưa có. */
export async function timHoSoNhap(maThuTuc: string): Promise<HoSoChiTiet | null> {
  const params = new URLSearchParams({ trangThai: "DRAFT", maThuTuc, kichThuoc: "1" });
  const { danhSach } = await api<KetQuaTrang<HoSoTomTat>>(`/api/ho-so?${params}`);
  return danhSach[0] ? layHoSo(danhSach[0].id) : null;
}

export function taoHoSoNhap(maThuTuc: string, duLieuToKhai: DuLieuToKhai) {
  return api<HoSoChiTiet>("/api/ho-so", { method: "POST", body: JSON.stringify({ maThuTuc, duLieuToKhai }) });
}

export function luuHoSoNhap(id: string, duLieuToKhai: DuLieuToKhai) {
  return api<HoSoChiTiet>(duongDan(id), { method: "PUT", body: JSON.stringify({ duLieuToKhai }) });
}

export function nopHoSo(id: string) {
  return api<HoSoChiTiet>(`${duongDan(id)}/nop`, { method: "POST" });
}

export function taiTepLen(id: string, maGiayTo: string, tep: File) {
  const body = new FormData();
  body.append("maGiayTo", maGiayTo);
  body.append("tep", tep);
  return api<ThongTinTep>(`${duongDan(id)}/tep`, { method: "POST", body });
}

export function xoaTep(id: string, idTep: string) {
  return api<void>(`${duongDan(id)}/tep/${encodeURIComponent(idTep)}`, { method: "DELETE" });
}

export function layNoiDungTep(id: string, idTep: string) {
  return apiBlob(`${duongDan(id)}/tep/${encodeURIComponent(idTep)}`);
}

/** Tải qua Blob vì thẻ <a> thường không gửi được Bearer token. */
export async function taiTepVe(id: string, tep: ThongTinTep) {
  const url = URL.createObjectURL(await layNoiDungTep(id, tep.id));
  const a = document.createElement("a");
  a.href = url;
  a.download = tep.tenTep;
  a.click();
  URL.revokeObjectURL(url);
}
