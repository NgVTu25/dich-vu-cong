/* Đăng nhập (API-CM-003): giữ token trong cookie HttpOnly, chỉ trả nguoiDung và hetHanLuc cho trình duyệt. */
import { goiBackend } from "@/lib/backend";
import { busy, NO_STORE } from "@/lib/forward";
import { luuPhien, rejectOrigin } from "@/lib/session";

export async function POST(req: Request) {
  const rejected = rejectOrigin(req);
  if (rejected) return rejected;
  // Không gửi token cũ, vì token hết hạn làm backend trả 401 dù API này không cần đăng nhập.
  const res = await goiBackend(req, "/api/xac-thuc/dang-nhap");
  if (!res.ok) return res;
  const phien = await luuPhien(res);
  if (!phien) return busy(502, res.headers.get("X-Trace-Id"));
  return Response.json({ nguoiDung: phien.nguoiDung, hetHanLuc: phien.hetHanLuc }, { headers: NO_STORE });
}
