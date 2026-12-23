/* Gọi REST API của officer-api qua máy chủ Next.js (src/app/api), tự gắn Bearer token và đổi lỗi thành ApiError. */
const TOKEN_KEY = "tthc.officer.token";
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

export const tokenStore = {
  get: () => (typeof window === "undefined" ? null : window.localStorage.getItem(TOKEN_KEY)),
  set: (token: string) => window.localStorage.setItem(TOKEN_KEY, token),
  clear: () => window.localStorage.removeItem(TOKEN_KEY),
};

type TuyChon = RequestInit & { auth?: boolean };

async function goi(path: string, { auth = true, ...init }: TuyChon): Promise<Response> {
  const headers = new Headers(init.headers);
  const token = auth ? tokenStore.get() : null;
  if (token) headers.set("Authorization", `Bearer ${token}`);
  if (init.body && !(init.body instanceof FormData)) headers.set("Content-Type", "application/json");
  const res = await fetch(path, { ...init, headers });
  if (!res.ok) {
    // Bỏ qua 401 đến muộn của phiên cũ khi người dùng đã đăng nhập lại.
    if (res.status === 401 && token && token === tokenStore.get()) {
      tokenStore.clear();
      window.dispatchEvent(new Event(AUTH_EXPIRED_EVENT));
    }
    const body = await res.json().catch(() => ({}));
    throw new ApiError(res.status, body.message ?? `Lỗi ${res.status}`, body.fields, body.code);
  }
  return res;
}

export async function api<T>(path: string, init: TuyChon = {}): Promise<T> {
  const res = await goi(path, init);
  return res.status === 204 ? (undefined as T) : res.json();
}

export async function apiBlob(path: string): Promise<Blob> {
  return (await goi(path, {})).blob();
}
