/* Chuyển tiếp mọi /api/... tới API_URL. */
import { forward } from "@/lib/forward";

const { API_URL } = process.env;
if (!API_URL) throw new Error("Thiếu API_URL, xem .env.example");

function handler(req: Request) {
  const { pathname, search } = new URL(req.url);
  return forward(req, `${API_URL}${pathname}${search}`);
}

export { handler as GET, handler as POST, handler as PUT, handler as PATCH, handler as DELETE };
