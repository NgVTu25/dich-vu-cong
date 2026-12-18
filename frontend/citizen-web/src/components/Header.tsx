/* Header cổng người dân: quốc hiệu, biểu trưng, điều hướng và trạng thái đăng nhập. */
"use client";

import { Suspense } from "react";
import Link from "next/link";
import { usePathname } from "next/navigation";
import { useAuth } from "./AuthProvider";

function StateEmblem() {
  return (
    <span
      aria-hidden="true"
      className="flex h-11 w-11 shrink-0 items-center justify-center rounded-full border-2 border-[#D4A017] bg-[#8B1515] shadow-xs"
    >
      <svg viewBox="0 0 36 36" className="h-7 w-7" fill="none">
        <circle cx="18" cy="18" r="15" stroke="#D4A017" strokeOpacity="0.45" strokeWidth="1" />
        <path
          d="M18 6.2L20.9 14.1L29.3 14.4L22.7 19.6L25 27.6L18 22.9L11 27.6L13.3 19.6L6.7 14.4L15.1 14.1L18 6.2Z"
          fill="#F5C518"
        />
      </svg>
    </span>
  );
}

function HeaderNav() {
  const { user, loading, logout } = useAuth();
  const pathname = usePathname();

  const navLinkClass = (active: boolean) =>
    `border-b-2 px-1 py-1.5 text-sm font-medium transition-colors ${
      active ? "border-[#D4A017] text-white" : "border-transparent text-red-100 hover:border-white/50 hover:text-white"
    }`;

  return (
    <nav className="flex flex-wrap items-center gap-3 text-sm sm:gap-4" data-testid="auth-nav">
      <Link href="/" className={navLinkClass(pathname === "/" || pathname.startsWith("/thu-tuc"))}>
        Thủ tục hành chính
      </Link>
      {loading ? null : user ? (
        <>
          <Link
            href="/ho-so"
            className={navLinkClass(pathname.startsWith("/ho-so"))}
            data-testid="nav-my-applications"
          >
            Hồ sơ của tôi
          </Link>
          <Link
            href="/thong-tin-ca-nhan"
            className={navLinkClass(pathname.startsWith("/thong-tin-ca-nhan"))}
            data-testid="nav-profile"
          >
            Thông tin cá nhân
          </Link>
          <span className="border-l border-white/25 pl-3 text-red-50">
            Xin chào, <b>{user.fullName}</b>
          </span>
          <button
            onClick={logout}
            className="rounded border border-[#F6E7B8]/70 bg-[#8B1515] px-3 py-1 text-xs font-medium text-white transition-colors hover:bg-[#7A1111]"
          >
            Đăng xuất
          </button>
        </>
      ) : (
        <div className="flex items-center gap-2 border-l border-white/25 pl-3">
          <Link
            href="/dang-nhap"
            className="rounded border border-white/50 px-3 py-1.5 text-sm font-medium text-white transition-colors hover:bg-white/10"
          >
            Đăng nhập
          </Link>
          <Link
            href="/dang-ky"
            className="rounded border border-[#F5C518] bg-[#FFFDF7] px-3 py-1.5 text-sm font-semibold text-[#8B1515] transition-colors hover:bg-[#F6E7B8]"
          >
            Đăng ký
          </Link>
        </div>
      )}
    </nav>
  );
}

export function Header() {
  return (
    <header className="bg-[#A61C1C] text-white shadow-xs">
      <div className="border-b border-[#D4A017]/50 bg-[#7A1111]">
        <div className="mx-auto flex max-w-6xl items-center justify-between px-4 py-1 text-[11px] tracking-wide text-[#F6E7B8]">
          <span className="font-semibold uppercase">Cộng hòa Xã hội Chủ nghĩa Việt Nam</span>
          <span className="hidden font-official italic sm:inline">Độc lập - Tự do - Hạnh phúc</span>
        </div>
      </div>

      <div className="border-b-[3px] border-[#D4A017]">
        <div className="mx-auto flex max-w-6xl flex-wrap items-center justify-between gap-3 px-4 py-3">
          <Link href="/" className="flex items-center gap-3 leading-tight">
            <StateEmblem />
            <div className="flex flex-col">
              <span className="font-official text-lg font-bold tracking-wide text-white sm:text-xl">
                CỔNG DỊCH VỤ CÔNG
              </span>
              <span className="text-xs text-[#F6E7B8]">
                Giải quyết thủ tục hành chính trực tuyến{" "}
                <span className="whitespace-nowrap">· Phân hệ công dân</span>
              </span>
            </div>
          </Link>

          <Suspense fallback={<nav className="min-h-8" data-testid="auth-nav" />}>
            <HeaderNav />
          </Suspense>
        </div>
      </div>
    </header>
  );
}
