/* Trang chủ tối giản hiển thị trạng thái đăng nhập và liên kết tới đăng nhập / đăng ký. */
"use client";

import Link from "next/link";
import { useAuth } from "@/components/AuthProvider";

export default function HomePage() {
  const { user, loading } = useAuth();

  return (
    <div className="mx-auto max-w-2xl gov-sheet border-t-[3px] border-t-[#A61C1C] p-6 sm:p-8">
      <p className="text-[11px] font-semibold uppercase tracking-wider text-[#8B1515]">Cổng Dịch vụ công</p>
      <h1 className="font-official mt-1 text-2xl font-bold text-[#1C1917]">Phân hệ người dân</h1>
      {!loading && user ? (
        <div className="mt-4 rounded border border-[#86EFAC] bg-[#F0FDF4] p-4 text-sm text-[#166534]">
          Xin chào <strong>{user.fullName}</strong> (tài khoản: <span className="tabular-nums">{user.username}</span>).
        </div>
      ) : (
        <div className="mt-4 space-y-4">
          <p className="text-sm text-[#57534E]">
            Đăng nhập bằng số CCCD đã được phê duyệt hoặc đăng ký tài khoản công dân mới để sử dụng dịch vụ công trực tuyến.
          </p>
          <div className="flex flex-wrap gap-3">
            <Link href="/dang-nhap" className="rounded border border-[#8B1515] bg-[#A61C1C] px-4 py-2 text-sm font-semibold text-white hover:bg-[#851414]">
              Đăng nhập
            </Link>
            <Link href="/dang-ky" className="rounded border border-[#D6CFC2] bg-white px-4 py-2 text-sm font-semibold text-[#1C1917] hover:bg-[#FAF7F2]">
              Đăng ký tài khoản
            </Link>
          </div>
        </div>
      )}
    </div>
  );
}
