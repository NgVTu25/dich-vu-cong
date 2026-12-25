/* Máy chủ Next.js gọi hộ trình duyệt để địa chỉ API thật không lộ ra ngoài. Chỉ dùng trong Route Handler. */
import { msg } from "@/lib/messages";

export const NO_STORE = { "Cache-Control": "no-store" };

export function busy(status: 403 | 502): Response {
  return Response.json({ message: msg("MSG-E999") }, { status, headers: NO_STORE });
}

/** Chuyển request tới `url`; chỉ gửi đi Content-Type và `headersThem`, chỉ trả về status, Content-Type và body. */
export async function forward(req: Request, url: string, headersThem?: Record<string, string>): Promise<Response> {
  const headers = new Headers(headersThem);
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
    return new Response(res.body, { status: res.status, headers: type ? { ...NO_STORE, "Content-Type": type } : NO_STORE });
  } catch (err) {
    console.error("Không gọi được API", err);
    return busy(502);
  }
}
