/* Thông tin cá nhân của cán bộ đang đăng nhập (SCR-OFF-007). */
"use client";

import { useRequireAuth } from "@/components/AuthProvider";
import { SuaTaiKhoan } from "@/components/SuaTaiKhoan";

export default function TrangThongTinCaNhan() {
  const user = useRequireAuth();
  if (!user)
    return (
      <p role="status" className="text-sm text-[#475569]">
        Đang tải...
      </p>
    );
  return (
    <section className="gov-sheet border-t-[3px] border-t-[#16325C] p-5">
      <h1 className="font-official text-2xl font-bold">Thông tin cá nhân</h1>
      <dl className="mt-4 grid gap-x-6 gap-y-2 border-t border-[#D8E0EA] pt-4 text-sm md:grid-cols-[180px_1fr] [&_dt]:font-semibold [&_dt]:text-[#475569]">
        <dt>Họ và tên</dt>
        <dd>{user.hoTen}</dd>
        <dt>Tên đăng nhập</dt>
        <dd>{user.tenDangNhap}</dd>
        <dt>Vai trò</dt>
        <dd>{user.vaiTro === "ADMIN" ? "Quản trị" : "Cán bộ"}</dd>
        <dt>Đơn vị</dt>
        <dd>{user.donVi || "—"}</dd>
      </dl>
      <SuaTaiKhoan user={user} />
    </section>
  );
}
