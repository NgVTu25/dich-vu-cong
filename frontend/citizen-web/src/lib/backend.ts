/* Gọi backend của phân hệ, kèm khóa nội bộ và IP của trình duyệt (F-CM-004, F-CM-007). Chỉ dùng trong Route Handler. */
import { forward } from "@/lib/forward";

const { API_URL, INTERNAL_API_KEY } = process.env;
if (!API_URL || !INTERNAL_API_KEY) throw new Error("Thiếu API_URL hoặc INTERNAL_API_KEY, xem .env.example");
const KHOA_NOI_BO = INTERNAL_API_KEY;
// Số proxy tin cậy đứng trước web. Mỗi proxy thêm một IP vào cuối X-Forwarded-For, phần đứng trước đó trình duyệt giả được.
// 0 = không tin X-Forwarded-For. Để trống hoặc sai thì coi như có 1 proxy.
const CAU_HINH = process.env.CLIENT_IP_HOPS?.trim() ?? "";
const SO_PROXY = /^\d+$/.test(CAU_HINH) ? Number(CAU_HINH) : 1;

export function goiBackend(req: Request, duongDan: string, token?: string): Promise<Response> {
  // Backend chỉ tin X-Client-IP khi đi kèm khóa nội bộ, nên request đã đăng nhập cũng gửi khóa.
  const headers: Record<string, string> = { "X-Internal-Key": KHOA_NOI_BO };
  if (token) headers.Authorization = `Bearer ${token}`;
  const chuoiIp = req.headers.get("x-forwarded-for")?.split(",").map((s) => s.trim()).filter(Boolean);
  const ip = SO_PROXY > 0 ? chuoiIp?.at(-SO_PROXY) : undefined;
  if (ip) headers["X-Client-IP"] = ip;
  return forward(req, `${API_URL}${duongDan}`, headers);
}

export function goiVoiTokenLamMoi(duongDan: string, tokenLamMoi: string): Promise<Response> {
  const headers = { "Content-Type": "application/json" };
  return goiBackend(new Request("http://web", { method: "POST", headers, body: JSON.stringify({ tokenLamMoi }) }), duongDan);
}
