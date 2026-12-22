/* Danh mục tỉnh (/provinces/p) và xã của một tỉnh (/provinces/p/{mã}?depth=2) từ PROVINCES_API_URL. */
import { forward } from "@/lib/forward";

const { PROVINCES_API_URL } = process.env;
if (!PROVINCES_API_URL) throw new Error("Thiếu PROVINCES_API_URL, xem .env.example");

export async function GET(req: Request, { params }: { params: Promise<{ code?: string[] }> }) {
  const code = (await params).code?.[0] ?? "";
  return forward(req, `${PROVINCES_API_URL}/p/${encodeURIComponent(code)}${new URL(req.url).search}`);
}
