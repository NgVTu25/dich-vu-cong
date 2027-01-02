/* Chặn màn hình quản trị: chưa đăng nhập thì nhắc đăng nhập, vai trò khác ADMIN thì không gọi API. */
"use client";

import Link from "next/link";
import { useState } from "react";
import { useAuth } from "@/components/AuthProvider";
import { Alert } from "@/components/ui";
import { msg } from "@/lib/messages";

export function ChiAdmin({
  children,
  giuKhiHetPhien,
}: {
  children: React.ReactNode;
  /** Màn hình đang giữ phần chưa lưu: hết phiên thì không gỡ khỏi trang. */
  giuKhiHetPhien?: boolean;
}) {
  const { user, loading } = useAuth();
  const [daVao, setDaVao] = useState(false);
  if (user?.vaiTro === "ADMIN" && !daVao) setDaVao(true);
  if (loading)
    return (
      <p role="status" className="text-sm text-[#475569]">
        Đang tải...
      </p>
    );
  if (giuKhiHetPhien && daVao && (!user || user.vaiTro === "ADMIN")) {
    return (
      <>
        {!user && (
          <Alert>
            Phiên đăng nhập đã hết.{" "}
            <Link href="/dang-nhap" target="_blank" className="font-semibold underline">
              Đăng nhập lại ở thẻ mới
            </Link>{" "}
            rồi bấm Lưu.
          </Alert>
        )}
        {children}
      </>
    );
  }
  if (!user) {
    return (
      <p className="gov-sheet p-5 text-sm">
        Vui lòng{" "}
        <Link href="/dang-nhap" className="font-semibold text-[#16325C] underline">
          đăng nhập
        </Link>{" "}
        để tiếp tục.
      </p>
    );
  }
  if (user.vaiTro !== "ADMIN") return <Alert>{msg("MSG-E027")}</Alert>;
  return <>{children}</>;
}
