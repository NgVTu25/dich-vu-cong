/* Thanh tiêu đề dùng chung cho phân hệ công dân: Trang chủ, Đăng nhập, Đăng ký, Đăng xuất. */
"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useState } from "react";
import { useAuth } from "@/components/AuthProvider";
import { msg } from "@/lib/messages";

export function Header() {
  const { user, loading, logout } = useAuth();
  const router = useRouter();
  const [dangXuLy, setDangXuLy] = useState(false);
  // Gắn với user lúc bị lỗi để đăng nhập lại thì thông báo cũ tự mất.
  const [loiDangXuatCua, setLoiDangXuatCua] = useState<typeof user>(null);

  async function dangXuat() {
    setDangXuLy(true);
    setLoiDangXuatCua(null);
    try {
      await logout();
      router.push("/dang-nhap");
    } catch {
      setLoiDangXuatCua(user);
    } finally {
      setDangXuLy(false);
    }
  }

  return (
    <header className="border-b-[3px] border-[#D4A017] bg-[#A61C1C] text-white shadow-sm">
      <div className="mx-auto flex max-w-6xl flex-wrap items-center justify-between gap-3 px-4 py-3">
        <Link href="/" className="leading-tight">
          <div className="font-official text-lg font-bold tracking-wide">CỔNG DỊCH VỤ CÔNG</div>
          <div className="text-[11px] uppercase tracking-wider text-[#F6E7B8]">Phân hệ công dân</div>
        </Link>
        <nav className="flex items-center gap-3 text-sm font-medium">
          <Link href="/" className="rounded px-2.5 py-1.5 hover:bg-[#851414]">
            Trang chủ
          </Link>
          {!loading &&
            (user ? (
              <>
                <Link href="/ho-so" className="rounded px-2.5 py-1.5 hover:bg-[#851414]">
                  Hồ sơ của tôi
                </Link>
                <Link
                  href="/thong-tin-ca-nhan"
                  title="Thông tin cá nhân"
                  className="rounded bg-[#7A1111] px-2.5 py-1 text-xs hover:underline"
                >
                  {user.hoTen}
                </Link>
                <button
                  type="button"
                  onClick={dangXuat}
                  disabled={dangXuLy}
                  className="disabled:opacity-60 rounded border border-[#F6E7B8]/70 px-2.5 py-1 text-xs hover:bg-[#851414]"
                >
                  Đăng xuất
                </button>
                {loiDangXuatCua === user && (
                  <span role="alert" className="text-xs">
                    {msg("MSG-E999")}
                  </span>
                )}
              </>
            ) : (
              <>
                <Link href="/dang-nhap" className="rounded px-2.5 py-1.5 hover:bg-[#851414]">
                  Đăng nhập
                </Link>
                <Link
                  href="/dang-ky"
                  className="rounded bg-[#D4A017] px-3 py-1.5 font-semibold text-[#1C1917] hover:bg-[#e0b030]"
                >
                  Đăng ký
                </Link>
              </>
            ))}
        </nav>
      </div>
    </header>
  );
}
