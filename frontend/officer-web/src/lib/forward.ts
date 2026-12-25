/* Máy chủ Next.js gọi hộ trình duyệt để địa chỉ API thật không lộ ra ngoài. Chỉ dùng trong Route Handler. */
import { msg } from "@/lib/messages";

/** Chuyển request tới `url`; chỉ gửi đi Authorization, Content-Type và `headersThem`, chỉ trả về status, Content-Type và body. */
export async function forward(req: Request, url: string, headersThem?: Record<string, string>): Promise<Response> {
  const headers = new Headers(headersThem);
  for (const name of ["authorization", "content-type"]) {
    const value = req.headers.get(name);
    if (value) headers.set(name, value);
  }
  try {
    const res = await fetch(url, {
      method: req.method,
      headers,
      body: req.method === "GET" ? undefined : await req.arrayBuffer(),
      cache: "no-store",
      signal: AbortSignal.timeout(30_000),
    });
    const type = res.headers.get("content-type");
    return new Response(res.body, { status: res.status, headers: type ? { "Content-Type": type } : {} });
  } catch (err) {
    console.error("Không gọi được API", err);
    return Response.json({ message: msg("MSG-E999") }, { status: 502 });
  }
}
