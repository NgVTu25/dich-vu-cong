/* Gọi backend của phân hệ; chỉ request không có access token mới kèm khóa nội bộ (F-CM-004). Chỉ dùng trong Route Handler. */
import { forward } from "@/lib/forward";

const { API_URL, INTERNAL_API_KEY } = process.env;
if (!API_URL || !INTERNAL_API_KEY) throw new Error("Thiếu API_URL hoặc INTERNAL_API_KEY, xem .env.example");
const KHOA_NOI_BO = INTERNAL_API_KEY;

export function goiBackend(req: Request, duongDan: string, token?: string): Promise<Response> {
  const headers: Record<string, string> = token
    ? { Authorization: `Bearer ${token}` }
    : { "X-Internal-Key": KHOA_NOI_BO };
  return forward(req, `${API_URL}${duongDan}`, headers);
}

export function goiVoiTokenLamMoi(duongDan: string, tokenLamMoi: string): Promise<Response> {
  const headers = { "Content-Type": "application/json" };
  return goiBackend(
    new Request("http://web", { method: "POST", headers, body: JSON.stringify({ tokenLamMoi }) }),
    duongDan,
  );
}
