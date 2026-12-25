/* Chuyển tiếp mọi /api/... tới backend. */
import { goiBackend } from "@/lib/backend";

function handler(req: Request) {
  const { pathname, search } = new URL(req.url);
  return goiBackend(req, `${pathname}${search}`);
}

export { handler as GET, handler as POST, handler as PUT, handler as PATCH, handler as DELETE };
