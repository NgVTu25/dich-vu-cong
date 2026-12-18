/*
 * Gọi REST API của backend: tự gắn Bearer token; lỗi {status, message, fields?} được ném thành ApiError để màn
 * hình hiển thị. Tệp cũng tải qua đây vì thẻ <a href> không gửi được token.
 */
export const API_URL = process.env.NEXT_PUBLIC_API_URL ?? "http://localhost:8081";

const TOKEN_KEY = "tthc.citizen.token";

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

export const tokenStore = {
  get: () => (typeof window === "undefined" ? null : window.localStorage.getItem(TOKEN_KEY)),
  set: (token: string) => window.localStorage.setItem(TOKEN_KEY, token),
  clear: () => window.localStorage.removeItem(TOKEN_KEY),
};

export async function api<T>(path: string, init: RequestInit = {}): Promise<T> {
  const headers = new Headers(init.headers);
  const token = tokenStore.get();
  if (token) headers.set("Authorization", `Bearer ${token}`);
  if (init.body && !(init.body instanceof FormData)) headers.set("Content-Type", "application/json");

  const res = await fetch(`${API_URL}${path}`, { ...init, headers });
  if (!res.ok) {
    const body = await res.json().catch(() => ({}));
    throw new ApiError(res.status, body.message ?? `Lỗi ${res.status}`, body.fields, body.code);
  }
  return res.status === 204 ? (undefined as T) : res.json();
}

export async function apiBlob(path: string): Promise<Blob> {
  const headers = new Headers();
  const token = tokenStore.get();
  if (token) headers.set("Authorization", `Bearer ${token}`);
  const res = await fetch(`${API_URL}${path}`, { headers });
  if (!res.ok) {
    const body = await res.json().catch(() => ({}));
    throw new ApiError(res.status, body.message ?? `Lỗi ${res.status}`, body.fields, body.code);
  }
  return res.blob();
}
