/* Gọi API tài khoản cá nhân cán bộ: cập nhật email/SĐT (API-OFF-012), đổi mật khẩu (API-OFF-013). */
import { api } from "./api";
import type { UserInfo } from "./types";

export function updateProfile(payload: { email: string; phone: string }) {
  return api<UserInfo>("/api/auth/me", {
    method: "PUT",
    body: JSON.stringify(payload),
  });
}

export function changePassword(payload: { currentPassword: string; newPassword: string }) {
  return api<void>("/api/auth/me/password", {
    method: "PUT",
    body: JSON.stringify(payload),
  });
}
