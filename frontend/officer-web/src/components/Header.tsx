/* Header phân hệ cán bộ: [Hồ sơ], [Duyệt tài khoản], họ tên, [Đăng xuất] (DD-SCR-OFF-006 bước 4). */
"use client";

import { Suspense } from "react";
import Link from "next/link";
import { usePathname, useRouter } from "next/navigation";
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
  const router = useRouter();
  const pathname = usePathname();

  const navClass = (active: boolean) =>
    `border-b-2 px-1 py-1.5 text-sm font-medium transition-colors ${
      active ? "border-[#D4A017] text-white" : "border-transparent text-slate-200 hover:border-white/50 hover:text-white"
    }`;

  return (
    <nav className="flex flex-wrap items-center gap-4 text-sm" data-testid="auth-nav">
      {loading || !user ? null : (
        <>
          <Link
            href="/ho-so"
            className={navClass(pathname.startsWith("/ho-so"))}
            data-testid="nav-applications"
          >
            Hồ sơ
          </Link>
          <Link
            href="/tai-khoan"
            className={navClass(pathname.startsWith("/tai-khoan"))}
            data-testid="nav-accounts"
          >
            Duyệt tài khoản
          </Link>
          <Link
            href="/thong-tin-ca-nhan"
            className={navClass(pathname.startsWith("/thong-tin-ca-nhan"))}
            data-testid="nav-profile"
          >
            Thông tin cá nhân
          </Link>
          <span className="border-l border-white/25 pl-3 text-slate-100">
            Xin chào, <b>{user.fullName}</b>
          </span>
          <button
            onClick={() => {
              logout();
              router.push("/dang-nhap");
            }}
            className="rounded border border-[#F6E7B8]/70 bg-[#0F2342] px-3 py-1 text-xs font-medium text-white transition-colors hover:bg-[#0B1A33]"
          >
            Đăng xuất
          </button>
        </>
      )}
    </nav>
  );
}

export function Header() {
  return (
    <header className="bg-[#16325C] text-white shadow-xs">
      <div className="border-b border-[#D4A017]/50 bg-[#0F2342]">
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
                Hệ thống Tiếp nhận & Thẩm định Hồ sơ{" "}
                <span className="whitespace-nowrap">· Phân hệ Cán bộ</span>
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
