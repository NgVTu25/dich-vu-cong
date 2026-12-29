/* Trang đăng nhập cán bộ (POST /api/xac-thuc/dang-nhap qua AuthProvider). */
"use client";

import { useRouter, useSearchParams } from "next/navigation";
import { Suspense, useState } from "react";
import { useAuth } from "@/components/AuthProvider";
import { Alert, Button, Field, Notice } from "@/components/ui";
import { ApiError } from "@/lib/api";
import { msg } from "@/lib/messages";

function ThongBaoDoiMatKhau() {
  return useSearchParams().get("daDoiMatKhau") === "1" ? <Notice>{msg("MSG-I015")}</Notice> : null;
}

export default function TrangDangNhap() {
  const { login } = useAuth();
  const router = useRouter();
  const [error, setError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  async function onSubmit(e: React.FormEvent<HTMLFormElement>) {
    e.preventDefault();
    const form = new FormData(e.currentTarget);
    setSubmitting(true);
    setError(null);
    try {
      await login(String(form.get("tenDangNhap") ?? ""), String(form.get("matKhau") ?? ""));
      router.push("/");
    } catch (err) {
      setError(err instanceof ApiError ? err.message : msg("MSG-E999"));
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="mx-auto max-w-md gov-sheet border-t-[3px] border-t-[#16325C] p-6 sm:p-7">
      <div className="mb-5 border-b border-[#D8E0EA] pb-4 text-center">
        <p className="text-[11px] font-semibold uppercase tracking-wider text-[#16325C]">
          Hệ thống Giải quyết TTHC
        </p>
        <h1 className="font-official mt-1 text-2xl font-bold text-[#172030]">Đăng nhập cán bộ</h1>
        <p className="mt-1 text-xs text-[#475569]">Cổng tiếp nhận, đối chiếu và xử lý hồ sơ nghiệp vụ</p>
      </div>
      <form onSubmit={onSubmit} className="space-y-4">
        <Suspense fallback={null}>
          <ThongBaoDoiMatKhau />
        </Suspense>
        <Field label="Tên đăng nhập" name="tenDangNhap" required autoComplete="username" />
        <Field label="Mật khẩu" name="matKhau" type="password" required autoComplete="current-password" />
        {error && <Alert>{error}</Alert>}
        <Button type="submit" disabled={submitting} className="w-full">
          {submitting ? "Đang đăng nhập..." : "Đăng nhập"}
        </Button>
      </form>
      <p className="mt-4 rounded border border-[#D8E0EA] bg-[#F8FAFC] px-3 py-2 text-center text-xs text-[#475569]">
        Tài khoản cán bộ: <span className="font-semibold text-[#172030]">canbo1</span> / Canbo@123
      </p>
    </div>
  );
}
