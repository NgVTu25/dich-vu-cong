/*
 * Trang đăng nhập người dân (POST /api/auth/login qua AuthProvider), kèm thông báo sau khi đăng ký hoặc đổi mật
 * khẩu.
 */
"use client";

import Link from "next/link";
import { useRouter, useSearchParams } from "next/navigation";
import { Suspense, useState } from "react";
import { useAuth } from "@/components/AuthProvider";
import { Alert, Button, Field, Notice } from "@/components/ui";
import { msg } from "@/lib/messages";

function RegisteredNotice() {
  const sp = useSearchParams();
  if (sp.get("changed") === "1") return <Notice>{msg("MSG-I015")}</Notice>;
  return sp.get("registered") === "1" ? <Notice>{msg("MSG-I005")}</Notice> : null;
}

export default function LoginPage() {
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
      await login(String(form.get("username")), String(form.get("password")));
      router.push("/");
    } catch (err) {
      setError((err as Error).message);
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="mx-auto max-w-md gov-sheet border-t-[3px] border-t-[#A61C1C] p-6 sm:p-7">
      <div className="mb-5 border-b border-[#E2DCD0] pb-4 text-center">
        <p className="text-[11px] font-semibold uppercase tracking-wider text-[#8B1515]">Cổng Dịch vụ công</p>
        <h1 className="font-official mt-1 text-2xl font-bold text-[#1C1917]">Đăng nhập công dân</h1>
        <p className="mt-1 text-xs text-[#57534E]">Sử dụng số CCCD hoặc tên tài khoản đã được phê duyệt</p>
      </div>
      <form onSubmit={onSubmit} className="space-y-4">
        <Suspense fallback={null}>
          <RegisteredNotice />
        </Suspense>
        {error && <Alert>{error}</Alert>}
        <Field label="Tên đăng nhập" name="username" required autoComplete="username" />
        <Field label="Mật khẩu" name="password" type="password" required autoComplete="current-password" />
        <Button type="submit" disabled={submitting} className="w-full">
          {submitting ? "Đang đăng nhập..." : "Đăng nhập"}
        </Button>
      </form>
      <p className="mt-5 border-t border-[#EFECE6] pt-4 text-center text-sm text-[#57534E]">
        Chưa có tài khoản?{" "}
        <Link href="/dang-ky" className="font-semibold text-[#A61C1C] hover:underline">
          Đăng ký tài khoản
        </Link>
      </p>
      <p className="mt-3 rounded border border-[#E2DCD0] bg-[#FAF7F2] px-3 py-2 text-center text-xs text-[#57534E]">
        Tài khoản demo: <span className="tabular-nums font-semibold text-[#1C1917]">001090000001</span> / Congdan@123
      </p>
    </div>
  );
}
