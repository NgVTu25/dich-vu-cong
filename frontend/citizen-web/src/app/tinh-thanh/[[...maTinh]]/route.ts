/* Danh mục tỉnh (/tinh-thanh) và xã của một tỉnh (/tinh-thanh/{maTinh}) từ PROVINCES_API_URL. */
import { forward } from "@/lib/forward";

const { PROVINCES_API_URL } = process.env;
if (!PROVINCES_API_URL) throw new Error("Thiếu PROVINCES_API_URL, xem .env.example");

export async function GET(req: Request, { params }: { params: Promise<{ maTinh?: string[] }> }) {
  const maTinh = (await params).maTinh?.[0];
  return forward(req, `${PROVINCES_API_URL}/p/${maTinh ? `${encodeURIComponent(maTinh)}?depth=2` : ""}`);
}
