/* Gọi backend của phân hệ; request không có access token thì kèm khóa nội bộ. Chỉ dùng trong Route Handler. */
import { forward } from "@/lib/forward";

const { API_URL, INTERNAL_API_KEY } = process.env;
if (!API_URL || !INTERNAL_API_KEY) throw new Error("Thiếu API_URL hoặc INTERNAL_API_KEY, xem .env.example");
const KHOA_NOI_BO = INTERNAL_API_KEY;

export function goiBackend(req: Request, duongDan: string): Promise<Response> {
  return forward(req, `${API_URL}${duongDan}`, req.headers.has("authorization") ? undefined : { "X-Internal-Key": KHOA_NOI_BO });
}
