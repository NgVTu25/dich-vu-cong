/* Chặn quản trị ở màn hình hồ sơ và tài khoản người dân, không gọi API. Trang con tự xử lý khi chưa đăng nhập. */
"use client";

import { useAuth } from "@/components/AuthProvider";
import { Alert } from "@/components/ui";
import { msg } from "@/lib/messages";

export function ChiCanBo({ children }: { children: React.ReactNode }) {
  const { user } = useAuth();
  if (user?.vaiTro === "ADMIN") return <Alert>{msg("MSG-E027")}</Alert>;
  return <>{children}</>;
}
