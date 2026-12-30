/* Gọi REST API hồ sơ phía cán bộ (API-OFF-001..004, 008, 009) và nhãn trạng thái, thao tác. */
import { api, apiBlob } from "./api";
import type { DoiChieuHoSo, HoSoChiTiet, HoSoTomTat, KetQuaTrang, QuyetDinh, ThongTinTep, TrangThaiHoSo } from "./types";

export const NHAN_TRANG_THAI_HO_SO: Record<TrangThaiHoSo | "DRAFT", string> = {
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

// shortcut: danh sách thủ tục cố định, đổi sang gọi API khi officer-api có API danh mục thủ tục.
export const TEN_THU_TUC = { TAM_TRU: "Đăng ký tạm trú", TAM_VANG: "Khai báo tạm vắng", GPLX: "Cấp đổi, cấp lại giấy phép lái xe" };

/** loc là query string của bộ lọc: trangThai, maThuTuc, tuKhoa. Gửi trong thân request vì từ khóa có thể là số CCCD. */
export function layDanhSachHoSo(loc: string, trang: number) {
  const body = JSON.stringify({ ...Object.fromEntries(new URLSearchParams(loc)), trang: String(trang) });
  return api<KetQuaTrang<HoSoTomTat>>("/api/ho-so/tim-kiem", { method: "POST", body });
}

export function layHoSo(id: string) {
  return api<HoSoChiTiet>(duongDan(id));
}

export function layDoiChieu(id: string) {
  return api<DoiChieuHoSo>(`${duongDan(id)}/doi-chieu`);
}

/** Hỏi xác nhận rồi tiếp nhận; trả null khi người dùng hủy. */
export async function tiepNhanHoSo(id: string): Promise<HoSoChiTiet | null> {
  if (!window.confirm("Tiếp nhận xử lý hồ sơ này?")) return null;
  return api<HoSoChiTiet>(`${duongDan(id)}/tiep-nhan`, { method: "POST" });
}

/** Hỏi xác nhận rồi gửi quyết định; trả null khi người dùng hủy. */
export async function guiQuyetDinh(id: string, quyetDinh: QuyetDinh, ghiChu: string): Promise<HoSoChiTiet | null> {
  if (!window.confirm(`${NHAN_THAO_TAC[quyetDinh]} hồ sơ này?`)) return null;
  return api<HoSoChiTiet>(`${duongDan(id)}/quyet-dinh`, { method: "POST", body: JSON.stringify({ quyetDinh, ghiChu }) });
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
