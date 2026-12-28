/* Gọi REST API của officer-api qua máy chủ Next.js (src/app/api) và đổi lỗi thành ApiError. */
import { msg } from "./messages";

export const AUTH_EXPIRED_EVENT = "tthc:officer:auth-expired";

export class ApiError extends Error {
  constructor(
    public status: number,
    message: string,
    public fields?: Record<string, string>,
    public code?: string,
  ) {
    super(message);
  }
}

async function goi(path: string, init: RequestInit): Promise<Response> {
  const headers = new Headers(init.headers);
  if (init.body && !(init.body instanceof FormData)) headers.set("Content-Type", "application/json");
  const res = await fetch(path, { ...init, headers });
  if (!res.ok) {
    // 401 khi đăng nhập là sai mật khẩu, không phải hết phiên.
    if (res.status === 401 && path !== "/api/xac-thuc/dang-nhap") window.dispatchEvent(new Event(AUTH_EXPIRED_EVENT));
    const body = await res.json().catch(() => ({}));
    let message: string = body.message ?? `Lỗi ${res.status}`;
    if (res.status >= 500 && body.traceId) message += ` ${msg("MSG-I019", body.traceId)}`;
    throw new ApiError(res.status, message, body.fields, body.code);
  }
  return res;
}

export async function api<T>(path: string, init: RequestInit = {}): Promise<T> {
  const res = await goi(path, init);
  return res.status === 204 ? (undefined as T) : res.json();
}

export async function apiBlob(path: string): Promise<Blob> {
  return (await goi(path, {})).blob();
}
