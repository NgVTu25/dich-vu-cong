/* Thanh tiêu đề dùng chung cho phân hệ công dân: Trang chủ, Đăng nhập, Đăng ký, Đăng xuất. */
"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useAuth } from "@/components/AuthProvider";

export function Header() {
  const { user, loading, logout } = useAuth();
  const router = useRouter();

  return (
    <header className="border-b-[3px] border-[#D4A017] bg-[#A61C1C] text-white shadow-sm">
      <div className="mx-auto flex max-w-6xl flex-wrap items-center justify-between gap-3 px-4 py-3">
        <Link href="/" className="leading-tight">
          <div className="font-official text-lg font-bold tracking-wide">CỔNG DỊCH VỤ CÔNG</div>
          <div className="text-[11px] uppercase tracking-wider text-[#F6E7B8]">Phân hệ công dân</div>
        </Link>
        <nav className="flex items-center gap-3 text-sm font-medium">
          <Link href="/" className="rounded px-2.5 py-1.5 hover:bg-[#851414]">Trang chủ</Link>
          {!loading && (user ? (
            <>
              <span className="rounded bg-[#7A1111] px-2.5 py-1 text-xs">{user.fullName}</span>
              <button
                type="button"
                onClick={() => { logout(); router.push("/dang-nhap"); }}
                className="rounded border border-[#F6E7B8]/70 px-2.5 py-1 text-xs hover:bg-[#851414]"
              >
                Đăng xuất
              </button>
            </>
          ) : (
            <>
              <Link href="/dang-nhap" className="rounded px-2.5 py-1.5 hover:bg-[#851414]">Đăng nhập</Link>
              <Link href="/dang-ky" className="rounded bg-[#D4A017] px-3 py-1.5 font-semibold text-[#1C1917] hover:bg-[#e0b030]">
                Đăng ký
              </Link>
            </>
          ))}
        </nav>
      </div>
    </header>
  );
}
