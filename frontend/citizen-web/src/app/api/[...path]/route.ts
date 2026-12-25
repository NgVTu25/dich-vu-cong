/* Chuyển tiếp mọi /api/... tới backend, gắn token lấy từ cookie (F-CM-004). */
import { goiBackend } from "@/lib/backend";
import { NO_STORE } from "@/lib/forward";
import { layPhien, rejectOrigin, xoaPhien } from "@/lib/session";

async function handler(req: Request) {
  const { pathname, search } = new URL(req.url);
  // Chặn /api/xac-thuc/%64ang-nhap, /dang-nhap;x và /lam-moi: lọt qua đây thì token sẽ trả về trình duyệt.
  if (/[%;]|\/lam-moi$/.test(pathname)) return new Response(null, { status: 404, headers: NO_STORE });
  if (req.method !== "GET" && req.method !== "HEAD") {
    const rejected = rejectOrigin(req);
    if (rejected) return rejected;
  }
  const { token } = await layPhien();
  // Khách chưa đăng nhập không tạo lỗi 401 trong console.
  if (req.method === "GET" && pathname === "/api/xac-thuc/toi" && !token) {
    return new Response(null, { status: 204, headers: NO_STORE });
  }
  const res = await goiBackend(req, `${pathname}${search}`, token);
  if (res.status === 401) await xoaPhien();
  return res;
}

export { handler as GET, handler as POST, handler as PUT, handler as PATCH, handler as DELETE };
