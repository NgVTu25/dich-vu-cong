/* Trang chủ phân hệ cán bộ: hiển thị lời chào cán bộ khi đã đăng nhập hoặc nút đăng nhập. */
"use client";

import Link from "next/link";
import { useAuth } from "@/components/AuthProvider";

export default function HomePage() {
  const { user, loading } = useAuth();

  return (
    <div className="mx-auto max-w-2xl gov-sheet border-t-[3px] border-t-[#16325C] p-6 sm:p-8">
      <p className="text-[11px] font-semibold uppercase tracking-wider text-[#16325C]">
        Hệ thống Giải quyết TTHC
      </p>
      <h1 className="font-official mt-1 text-2xl font-bold text-[#172030]">Phân hệ cán bộ</h1>
      {!loading && user ? (
        <div className="mt-4 rounded border border-[#86EFAC] bg-[#F0FDF4] p-4 text-sm text-[#166534]">
          Xin chào <strong>{user.fullName}</strong> ({user.role}
          {user.agency ? ` · ${user.agency}` : ""}).
        </div>
      ) : (
        <div className="mt-4 space-y-4">
          <p className="text-sm text-[#475569]">
            Đăng nhập bằng tài khoản cán bộ được cấp nội bộ để tiếp nhận và xử lý hồ sơ nghiệp vụ.
          </p>
          <Link
            href="/dang-nhap"
            className="inline-block rounded border border-[#0F2342] bg-[#16325C] px-4 py-2 text-sm font-semibold text-white hover:bg-[#0F2342]"
          >
            Đăng nhập
          </Link>
        </div>
      )}
    </div>
  );
}
