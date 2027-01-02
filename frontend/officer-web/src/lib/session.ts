/* Hai cookie HttpOnly giữ phiên đăng nhập và kiểm tra Origin (F-CM-004). Chỉ dùng trong Route Handler. */
import { cookies } from "next/headers";
import { goiVoiTokenLamMoi } from "@/lib/backend";
import { busy } from "@/lib/forward";
import type { ThongTinNguoiDung } from "@/lib/types";

// Tên khác nhau giữa 2 web vì cookie không phân biệt cổng.
const TOKEN = "tthc_officer_token";
const TOKEN_LAM_MOI = "tthc_officer_refresh";
const THUOC_TINH = {
  httpOnly: true,
  sameSite: "strict",
  secure: process.env.NODE_ENV === "production",
  path: "/api",
} as const;

type Phien = {
  token: string;
  hetHanLuc: string;
  tokenLamMoi: string | null;
  tokenLamMoiHetHanLuc: string | null;
  nguoiDung: ThongTinNguoiDung;
};

export async function layPhien() {
  const kho = await cookies();
  return { token: kho.get(TOKEN)?.value, tokenLamMoi: kho.get(TOKEN_LAM_MOI)?.value };
}

/** Cất token vào cookie; null khi backend trả thiếu hoặc sai dữ liệu. */
export async function luuPhien(res: Response): Promise<Phien | null> {
  const phien: Phien | null = await res.json().catch(() => null);
  const saiHan = (han: string | null) => Number.isNaN(Date.parse(han ?? ""));
  if (
    !phien?.token ||
    !phien.nguoiDung ||
    saiHan(phien.hetHanLuc) ||
    (phien.tokenLamMoi && saiHan(phien.tokenLamMoiHetHanLuc))
  ) {
    console.error(`session.invalid_response status=${res.status} traceId=${res.headers.get("X-Trace-Id")}`);
    return null;
  }
  const kho = await cookies();
  kho.set(TOKEN, phien.token, { ...THUOC_TINH, expires: new Date(phien.hetHanLuc) });
  // Không có token làm mới: một request khác vừa đổi và đã gửi token mới về trình duyệt.
  if (phien.tokenLamMoi)
    kho.set(TOKEN_LAM_MOI, phien.tokenLamMoi, { ...THUOC_TINH, expires: new Date(phien.tokenLamMoiHetHanLuc!) });
  return phien;
}

export async function xoaPhien() {
  const kho = await cookies();
  for (const name of [TOKEN, TOKEN_LAM_MOI]) kho.delete({ ...THUOC_TINH, name });
}

/** Trả access token mới, undefined khi phiên đã hết, hoặc response 502 khi backend lỗi (giữ nguyên cookie). */
export async function lamMoiPhien(tokenLamMoi: string): Promise<string | undefined | Response> {
  const res = await goiVoiTokenLamMoi("/api/xac-thuc/lam-moi", tokenLamMoi);
  if (res.status === 401) return xoaPhien().then(() => undefined);
  return (res.ok && (await luuPhien(res))?.token) || busy(502, res.headers.get("X-Trace-Id"));
}

/** Trả response 403 khi Origin không khớp địa chỉ web, null khi hợp lệ. */
export function rejectOrigin(req: Request): Response | null {
  const origin = req.headers.get("origin");
  if (origin && URL.canParse(origin) && new URL(origin).host === req.headers.get("host")) return null;
  console.warn(`origin.rejected method=${req.method} path=${new URL(req.url).pathname} origin=${origin}`);
  return busy(403);
}
