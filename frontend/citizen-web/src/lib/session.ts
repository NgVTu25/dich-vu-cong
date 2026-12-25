/* Cookie HttpOnly giữ access token và kiểm tra Origin (F-CM-004). Chỉ dùng trong Route Handler. */
import { cookies } from "next/headers";
import { busy } from "@/lib/forward";
import type { ThongTinNguoiDung } from "@/lib/types";

// Tên khác nhau giữa 2 web vì cookie không phân biệt cổng.
const TOKEN = "tthc_citizen_token";
const THUOC_TINH = {
  httpOnly: true,
  sameSite: "strict",
  secure: process.env.NODE_ENV === "production",
  path: "/api",
} as const;

type Phien = { token: string; hetHanLuc: string; nguoiDung: ThongTinNguoiDung };

export async function layPhien() {
  return { token: (await cookies()).get(TOKEN)?.value };
}

/** Cất token vào cookie; null khi backend trả thiếu hoặc sai dữ liệu. */
export async function luuPhien(res: Response): Promise<Phien | null> {
  const phien: Phien | null = await res.json().catch(() => null);
  if (!phien?.token || !phien.nguoiDung || Number.isNaN(Date.parse(phien.hetHanLuc ?? ""))) {
    console.error(`session.invalid_response status=${res.status}`);
    return null;
  }
  (await cookies()).set(TOKEN, phien.token, { ...THUOC_TINH, expires: new Date(phien.hetHanLuc) });
  return phien;
}

export async function xoaPhien() {
  (await cookies()).delete({ ...THUOC_TINH, name: TOKEN });
}

/** Trả response 403 khi Origin không khớp địa chỉ web, null khi hợp lệ. */
export function rejectOrigin(req: Request): Response | null {
  const origin = req.headers.get("origin");
  if (origin && URL.canParse(origin) && new URL(origin).host === req.headers.get("host")) return null;
  console.warn(`origin.rejected method=${req.method} path=${new URL(req.url).pathname} origin=${origin}`);
  return busy(403);
}
