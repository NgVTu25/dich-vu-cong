/* Đăng xuất (API-CM-004): xóa cookie; chưa đăng nhập vẫn trả 204. */
import { NO_STORE } from "@/lib/forward";
import { rejectOrigin, xoaPhien } from "@/lib/session";

export async function POST(req: Request) {
  const rejected = rejectOrigin(req);
  if (rejected) return rejected;
  await xoaPhien();
  return new Response(null, { status: 204, headers: NO_STORE });
}
