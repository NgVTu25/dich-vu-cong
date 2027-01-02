/* Thanh tiêu đề dùng chung cho phân hệ cán bộ: Trang chủ, Hồ sơ, Duyệt tài khoản, Đăng nhập, Đăng xuất. */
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
    <header className="border-b-[3px] border-[#C9971A] bg-[#16325C] text-white shadow-sm">
      <div className="mx-auto flex max-w-6xl flex-wrap items-center justify-between gap-3 px-4 py-3">
        <Link href="/" className="leading-tight">
          <div className="font-official text-lg font-bold tracking-wide">CỔNG CÁN BỘ · GIẢI QUYẾT TTHC</div>
          <div className="text-[11px] uppercase tracking-wider text-[#E2E8F0]">Phân hệ nghiệp vụ nội bộ</div>
        </Link>
        <nav className="flex flex-wrap items-center gap-3 text-sm font-medium">
          <Link href="/" className="rounded px-2.5 py-1.5 hover:bg-[#0F2342]">
            Trang chủ
          </Link>
          {!loading &&
            (user ? (
              <>
                {user.vaiTro !== "ADMIN" && (
                  <Link href="/ho-so" className="rounded px-2.5 py-1.5 hover:bg-[#0F2342]">
                    Hồ sơ
                  </Link>
                )}
                {user.vaiTro !== "ADMIN" && (
                  <Link href="/tai-khoan" className="rounded px-2.5 py-1.5 hover:bg-[#0F2342]">
                    Duyệt tài khoản
                  </Link>
                )}
                {user.vaiTro === "ADMIN" && (
                  <Link href="/tai-khoan-can-bo" className="rounded px-2.5 py-1.5 hover:bg-[#0F2342]">
                    Cán bộ
                  </Link>
                )}
                {user.vaiTro === "ADMIN" && (
                  <Link href="/bieu-mau" className="rounded px-2.5 py-1.5 hover:bg-[#0F2342]">
                    Biểu mẫu
                  </Link>
                )}
                {user.vaiTro === "ADMIN" && (
                  <Link href="/thong-ke" className="rounded px-2.5 py-1.5 hover:bg-[#0F2342]">
                    Thống kê
                  </Link>
                )}
                {user.vaiTro === "ADMIN" && (
                  <Link href="/nhat-ky" className="rounded px-2.5 py-1.5 hover:bg-[#0F2342]">
                    Nhật ký
                  </Link>
                )}
                <Link
                  href="/thong-tin-ca-nhan"
                  title="Thông tin cá nhân"
                  className="rounded bg-[#0F2342] px-2.5 py-1 text-xs hover:underline"
                >
                  {user.hoTen}
                </Link>
                <button
                  type="button"
                  onClick={dangXuat}
                  disabled={dangXuLy}
                  className="disabled:opacity-60 rounded border border-[#CBD5E1]/70 px-2.5 py-1 text-xs hover:bg-[#0F2342]"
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
              <Link
                href="/dang-nhap"
                className="rounded bg-[#C9971A] px-3 py-1.5 font-semibold text-[#0F2342] hover:bg-[#d8a62a]"
              >
                Đăng nhập
              </Link>
            ))}
        </nav>
      </div>
    </header>
  );
}
