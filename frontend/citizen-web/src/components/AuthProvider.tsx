/* Lưu trạng thái đăng nhập công dân (React Context) qua JWT trong localStorage. */
"use client";

import { createContext, useCallback, useContext, useEffect, useState } from "react";
import { api, tokenStore } from "@/lib/api";
import type { KetQuaDangNhap, ThongTinNguoiDung } from "@/lib/types";

type AuthState = {
  user: ThongTinNguoiDung | null;
  loading: boolean;
  login: (tenDangNhap: string, matKhau: string) => Promise<void>;
  logout: () => void;
};

const AuthContext = createContext<AuthState | null>(null);

export function AuthProvider({ children }: { children: React.ReactNode }) {
  const [user, setUser] = useState<ThongTinNguoiDung | null>(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    let cancelled = false;
    async function restoreSession() {
      let current: ThongTinNguoiDung | null = null;
      if (tokenStore.get()) {
        try {
          current = await api<ThongTinNguoiDung>("/api/xac-thuc/toi");
        } catch {
          tokenStore.clear();
        }
      }
      if (!cancelled) {
        setUser(current);
        setLoading(false);
      }
    }
    restoreSession();
    return () => { cancelled = true; };
  }, []);

  const login = useCallback(async (tenDangNhap: string, matKhau: string) => {
    const res = await api<KetQuaDangNhap>("/api/xac-thuc/dang-nhap", {
      method: "POST",
      body: JSON.stringify({ tenDangNhap, matKhau }),
    });
    tokenStore.set(res.token);
    setUser(res.nguoiDung);
  }, []);

  const logout = useCallback(() => {
    tokenStore.clear();
    setUser(null);
  }, []);

  return <AuthContext.Provider value={{ user, loading, login, logout }}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error("useAuth phải dùng bên trong <AuthProvider>");
  return ctx;
}
