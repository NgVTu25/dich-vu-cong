/* Máy chủ Next.js gọi hộ trình duyệt để địa chỉ API thật không lộ ra ngoài. Chỉ dùng trong Route Handler. */
import { msg } from "@/lib/messages";

export const NO_STORE = { "Cache-Control": "no-store" };

export function busy(status: 403 | 502, traceId?: string | null): Response {
  return Response.json(
    { message: msg("MSG-E999"), ...(traceId && { traceId }) },
    { status, headers: { ...NO_STORE, ...(traceId && { "X-Trace-Id": traceId }) } },
  );
}

/** Chuyển request tới `url`; chỉ gửi đi Content-Type và `headersThem`, chỉ trả về status, Content-Type và body. */
export async function forward(req: Request, url: string, headersThem?: Record<string, string>): Promise<Response> {
  const headers = new Headers(headersThem);
  // Mã tra cứu nối log của web với log của BE (DD_F-CM-003 bước 5); không nhận mã của trình duyệt.
  const traceId = crypto.randomUUID();
  headers.set("X-Trace-Id", traceId);
  const contentType = req.headers.get("content-type");
  if (contentType) headers.set("Content-Type", contentType);
  try {
    const res = await fetch(url, {
      method: req.method,
      headers,
      body: req.method === "GET" || req.method === "HEAD" ? undefined : await req.arrayBuffer(),
      cache: "no-store",
      signal: AbortSignal.timeout(30_000),
    });
    const type = res.headers.get("content-type");
    const phanHoi = { ...NO_STORE, "X-Trace-Id": traceId, ...(type && { "Content-Type": type }) };
    return new Response(res.body, { status: res.status, headers: phanHoi });
  } catch (err) {
    console.error(`api.unreachable traceId=${traceId}`, err);
    return busy(502, traceId);
  }
}
