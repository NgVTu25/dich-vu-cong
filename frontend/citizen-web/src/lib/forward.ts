/* Máy chủ Next.js gọi hộ trình duyệt để địa chỉ API thật không lộ ra ngoài. Chỉ dùng trong Route Handler. */
import { msg } from "@/lib/messages";

const DUNG_LUONG_TOI_DA = 12 * 1024 * 1024; // đủ cho 1 tệp 10 MB và phần bao multipart

/** Đọc thân request vào bộ nhớ; trả null ngay khi vượt DUNG_LUONG_TOI_DA. Đếm byte thật vì Content-Length có thể vắng mặt. */
async function docThan(req: Request): Promise<Blob | null> {
  const cacPhan: BlobPart[] = [];
  let soByte = 0;
  const reader = req.body?.getReader();
  for (let phan = await reader?.read(); phan?.value; phan = await reader?.read()) {
    soByte += phan.value.byteLength;
    // Không cancel(): hủy luồng sẽ đóng kết nối trước khi trình duyệt nhận được 413.
    if (soByte > DUNG_LUONG_TOI_DA) return null;
    cacPhan.push(phan.value);
  }
  return new Blob(cacPhan);
}

/** Chuyển request tới `url`; chỉ gửi đi Authorization và Content-Type, chỉ trả về status, Content-Type và body. */
export async function forward(req: Request, url: string): Promise<Response> {
  const headers = new Headers();
  for (const name of ["authorization", "content-type"]) {
    const value = req.headers.get(name);
    if (value) headers.set(name, value);
  }
  try {
    const than = req.method === "GET" ? undefined : await docThan(req);
    if (than === null) return Response.json({ code: "MSG-E013", message: msg("MSG-E013", "10 MB") }, { status: 413 });
    const res = await fetch(url, {
      method: req.method,
      headers,
      body: than,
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
