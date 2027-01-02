/* Thông tin cá nhân của người đang đăng nhập (SCR-CIT-006). */
"use client";

import { useRequireAuth } from "@/components/AuthProvider";
import { SuaTaiKhoan } from "@/components/SuaTaiKhoan";

export default function TrangThongTinCaNhan() {
  const user = useRequireAuth();
  if (!user)
    return (
      <p role="status" className="text-sm text-[#57534E]">
        Đang tải...
      </p>
    );
  return (
    <section className="gov-sheet border-t-[3px] border-t-[#A61C1C] p-5">
      <h1 className="font-official text-2xl font-bold">Thông tin cá nhân</h1>
      <dl className="mt-4 grid gap-x-6 gap-y-2 border-t border-[#E2DCD0] pt-4 text-sm md:grid-cols-[180px_1fr] [&_dt]:font-semibold [&_dt]:text-[#57534E]">
        <dt>Họ và tên</dt>
        <dd>{user.hoTen}</dd>
        <dt>Số CCCD</dt>
        <dd className="tabular-nums">{user.soCccd}</dd>
        <dt>Địa chỉ</dt>
        <dd>{[user.diaChiChiTiet, user.tenXa, user.tenTinh].filter(Boolean).join(", ")}</dd>
      </dl>
      <SuaTaiKhoan user={user} />
    </section>
  );
}
