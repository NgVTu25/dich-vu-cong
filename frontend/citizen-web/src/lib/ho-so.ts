/* Gọi REST API hồ sơ của người dân (API-CIT-002..009, API-CIT-017). */
import { api, apiBlob } from "./api";
import type { DuLieuToKhai, HoSoChiTiet, HoSoTomTat, KetQuaTrang, ThongTinTep, TrangThaiHoSo } from "./types";

export const NHAN_TRANG_THAI_HO_SO: Record<TrangThaiHoSo, string> = {
  DRAFT: "Nháp",
  SUBMITTED: "Đã nộp",
  IN_REVIEW: "Đang xử lý",
  NEED_SUPPLEMENT: "Cần bổ sung",
  APPROVED: "Đã duyệt",
  REJECTED: "Từ chối",
};

export const NHAN_THAO_TAC: Record<string, string> = {
  CREATE: "Tạo hồ sơ",
  SUBMIT: "Nộp hồ sơ",
  RESUBMIT: "Nộp bổ sung",
  RECEIVE: "Tiếp nhận xử lý",
  APPROVE: "Phê duyệt",
  REJECT: "Từ chối",
  AUTO_REJECT: "Tự động từ chối",
  REQUEST_SUPPLEMENT: "Yêu cầu bổ sung",
};

const duongDan = (id: string) => `/api/ho-so/${encodeURIComponent(id)}`;

export const layHoSo = (id: string) => api<HoSoChiTiet>(duongDan(id));

/** loc là query string của bộ lọc: trangThai, maThuTuc, maHoSo. */
export const layDanhSachHoSo = (loc: string, trang: number) =>
  api<KetQuaTrang<HoSoTomTat>>(`/api/ho-so?${loc}&trang=${trang}`);

/** Bản nháp mới nhất của thủ tục, null khi chưa có. */
export async function timHoSoNhap(maThuTuc: string): Promise<HoSoChiTiet | null> {
  const params = new URLSearchParams({ trangThai: "DRAFT", maThuTuc, kichThuoc: "1" });
  const { danhSach } = await api<KetQuaTrang<HoSoTomTat>>(`/api/ho-so?${params}`);
  return danhSach[0] ? layHoSo(danhSach[0].id) : null;
}

export function taoHoSoNhap(maThuTuc: string, duLieuToKhai: DuLieuToKhai, phienBanBieuMau: number) {
  return api<HoSoChiTiet>("/api/ho-so", {
    method: "POST",
    body: JSON.stringify({ maThuTuc, duLieuToKhai, phienBanBieuMau }),
  });
}

export function luuHoSoNhap(id: string, duLieuToKhai: DuLieuToKhai) {
  return api<HoSoChiTiet>(duongDan(id), { method: "PUT", body: JSON.stringify({ duLieuToKhai }) });
}

export function nopHoSo(id: string) {
  return api<HoSoChiTiet>(`${duongDan(id)}/nop`, { method: "POST" });
}

/** Tờ khai và tệp trong một request; gửi lại cùng id không tạo hồ sơ thứ hai. */
export function nopHoSoMotLan(
  id: string,
  toKhai: { maThuTuc: string; duLieuToKhai: DuLieuToKhai; phienBanBieuMau: number },
  cacTep: ThongTinTep[],
) {
  const body = new FormData();
  body.append("hoSo", new Blob([JSON.stringify(toKhai)], { type: "application/json" }));
  cacTep.forEach((t) => body.append(t.maGiayTo, t.tep!));
  return api<HoSoChiTiet>(`${duongDan(id)}/nop`, { method: "POST", body });
}

export function nopBoSungHoSo(id: string, ghiChu: string) {
  return api<HoSoChiTiet>(`${duongDan(id)}/nop-bo-sung`, { method: "POST", body: JSON.stringify({ ghiChu }) });
}

export function taiTepLen(id: string, maGiayTo: string, tep: File) {
  const body = new FormData();
  body.append("maGiayTo", maGiayTo);
  body.append("tep", tep);
  return api<ThongTinTep>(`${duongDan(id)}/tep`, { method: "POST", body });
}

export function xoaHoSoNhap(id: string) {
  return api<void>(duongDan(id), { method: "DELETE" });
}

export function xoaTep(id: string, idTep: string) {
  return api<void>(`${duongDan(id)}/tep/${encodeURIComponent(idTep)}`, { method: "DELETE" });
}

export function layNoiDungTep(id: string, idTep: string) {
  return apiBlob(`${duongDan(id)}/tep/${encodeURIComponent(idTep)}`);
}

/** Tải qua Blob vì thẻ <a> thường không gửi được Bearer token. */
export async function taiTepVe(id: string, tep: ThongTinTep) {
  const url = URL.createObjectURL(tep.tep ?? (await layNoiDungTep(id, tep.id)));
  const a = document.createElement("a");
  a.href = url;
  a.download = tep.tenTep;
  a.click();
  URL.revokeObjectURL(url);
}
