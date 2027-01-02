/* Lưu trạng thái đăng nhập cán bộ (React Context); token nằm trong cookie HttpOnly do máy chủ web giữ. */
"use client";

import { useRouter } from "next/navigation";
import { createContext, useCallback, useContext, useEffect, useState } from "react";
import { AUTH_EXPIRED_EVENT, api } from "@/lib/api";
import type { KetQuaDangNhap, ThongTinNguoiDung } from "@/lib/types";

type AuthState = {
  user: ThongTinNguoiDung | null;
  loading: boolean;
  login: (tenDangNhap: string, matKhau: string) => Promise<void>;
  logout: () => Promise<void>;
  updateUser: (user: ThongTinNguoiDung) => void;
};

// Bản cũ lưu token ở khóa này; phải xóa để token không còn trong trình duyệt.
const KHOA_TOKEN_CU = "tthc.officer.token";

const AuthContext = createContext<AuthState | null>(null);

export function AuthProvider({ children }: { children: React.ReactNode }) {
  const [user, setUser] = useState<ThongTinNguoiDung | null>(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    const onExpired = () => setUser(null);
    window.addEventListener(AUTH_EXPIRED_EVENT, onExpired);
    return () => window.removeEventListener(AUTH_EXPIRED_EVENT, onExpired);
  }, []);

  useEffect(() => {
    let cancelled = false;
    async function restoreSession() {
      let current: ThongTinNguoiDung | null = null;
      window.localStorage.removeItem(KHOA_TOKEN_CU);
      try {
        current = (await api<ThongTinNguoiDung | undefined>("/api/xac-thuc/toi")) ?? null;
      } catch {
        // Lỗi thì coi như chưa đăng nhập; máy chủ web tự xóa cookie khi phiên đã hết.
      }
      if (!cancelled) {
        setUser(current);
        setLoading(false);
      }
    }
    restoreSession();
    return () => {
      cancelled = true;
    };
  }, []);

  const login = useCallback(async (tenDangNhap: string, matKhau: string) => {
    const res = await api<KetQuaDangNhap>("/api/xac-thuc/dang-nhap", {
      method: "POST",
      body: JSON.stringify({ tenDangNhap, matKhau }),
    });
    setUser(res.nguoiDung);
  }, []);

  const logout = useCallback(async () => {
    await api("/api/xac-thuc/dang-xuat", { method: "POST" });
    setUser(null);
  }, []);

  return (
    <AuthContext.Provider value={{ user, loading, login, logout, updateUser: setUser }}>
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error("useAuth phải dùng bên trong <AuthProvider>");
  return ctx;
}

export function useRequireAuth(): ThongTinNguoiDung | null {
  const { user, loading } = useAuth();
  const router = useRouter();
  useEffect(() => {
    if (!loading && !user) router.replace("/dang-nhap");
  }, [loading, user, router]);
  return user;
}
