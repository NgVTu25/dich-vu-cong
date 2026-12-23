/* Thanh tiêu đề dùng chung cho phân hệ cán bộ: Trang chủ, Hồ sơ, Duyệt tài khoản, Đăng nhập, Đăng xuất. */
"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useAuth } from "@/components/AuthProvider";

export function Header() {
  const { user, loading, logout } = useAuth();
  const router = useRouter();

  return (
    <header className="border-b-[3px] border-[#C9971A] bg-[#16325C] text-white shadow-sm">
      <div className="mx-auto flex max-w-6xl flex-wrap items-center justify-between gap-3 px-4 py-3">
        <Link href="/" className="leading-tight">
          <div className="font-official text-lg font-bold tracking-wide">CỔNG CÁN BỘ · GIẢI QUYẾT TTHC</div>
          <div className="text-[11px] uppercase tracking-wider text-[#E2E8F0]">Phân hệ nghiệp vụ nội bộ</div>
        </Link>
        <nav className="flex items-center gap-3 text-sm font-medium">
          <Link href="/" className="rounded px-2.5 py-1.5 hover:bg-[#0F2342]">Trang chủ</Link>
          {!loading && (user ? (
            <>
              <Link href="/ho-so" className="rounded px-2.5 py-1.5 hover:bg-[#0F2342]">Hồ sơ</Link>
              <Link href="/tai-khoan" className="rounded px-2.5 py-1.5 hover:bg-[#0F2342]">Duyệt tài khoản</Link>
              <span className="rounded bg-[#0F2342] px-2.5 py-1 text-xs">{user.hoTen}</span>
              <button
                type="button"
                onClick={() => { logout(); router.push("/dang-nhap"); }}
                className="rounded border border-[#CBD5E1]/70 px-2.5 py-1 text-xs hover:bg-[#0F2342]"
              >
                Đăng xuất
              </button>
            </>
          ) : (
            <Link href="/dang-nhap" className="rounded bg-[#C9971A] px-3 py-1.5 font-semibold text-[#0F2342] hover:bg-[#d8a62a]">
              Đăng nhập
            </Link>
          ))}
        </nav>
      </div>
    </header>
  );
}
