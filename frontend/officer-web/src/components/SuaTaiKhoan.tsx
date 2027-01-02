/* Sửa email, số điện thoại và đổi mật khẩu (SCR-OFF-007). */
"use client";

import { useState } from "react";
import { useAuth } from "@/components/AuthProvider";
import { Alert, Button, Field, Notice } from "@/components/ui";
import { ApiError, api } from "@/lib/api";
import { msg } from "@/lib/messages";
import type { ThongTinNguoiDung } from "@/lib/types";

type Loi = { chung?: string; truong?: Record<string, string> };

function docLoi(err: unknown): Loi {
  if (!(err instanceof ApiError)) return { chung: msg("MSG-E999") };
  return err.fields ? { truong: err.fields } : { chung: err.message };
}

export function SuaTaiKhoan({ user }: { user: ThongTinNguoiDung }) {
  const { updateUser } = useAuth();
  const [loiLienHe, setLoiLienHe] = useState<Loi>({});
  const [daLuu, setDaLuu] = useState(false);
  const [loiMatKhau, setLoiMatKhau] = useState<Loi>({});
  const [dangGui, setDangGui] = useState<"lienHe" | "matKhau" | null>(null);

  async function luuLienHe(e: React.FormEvent<HTMLFormElement>) {
    e.preventDefault();
    const form = new FormData(e.currentTarget);
    setDangGui("lienHe");
    setLoiLienHe({});
    setDaLuu(false);
    try {
      const moi = await api<ThongTinNguoiDung>("/api/xac-thuc/toi", {
        method: "PUT",
        body: JSON.stringify({ email: form.get("email"), soDienThoai: form.get("soDienThoai") }),
      });
      updateUser(moi);
      setDaLuu(true);
    } catch (err) {
      setLoiLienHe(docLoi(err));
    } finally {
      setDangGui(null);
    }
  }

  async function doiMatKhau(e: React.FormEvent<HTMLFormElement>) {
    e.preventDefault();
    const form = new FormData(e.currentTarget);
    setLoiMatKhau({});
    if (form.get("matKhauMoi") !== form.get("xacNhanMatKhau")) {
      setLoiMatKhau({ truong: { xacNhanMatKhau: msg("MSG-E004") } });
      return;
    }
    setDangGui("matKhau");
    try {
      await api("/api/xac-thuc/toi/mat-khau", {
        method: "PUT",
        body: JSON.stringify({ matKhauHienTai: form.get("matKhauHienTai"), matKhauMoi: form.get("matKhauMoi") }),
      });
    } catch (err) {
      setLoiMatKhau(docLoi(err));
      setDangGui(null);
      return;
    }
    // Mật khẩu đã đổi và mọi phiên đã bị thu hồi: xóa cookie rồi tải lại trang đăng nhập.
    await api("/api/xac-thuc/dang-xuat", { method: "POST" }).catch(() => {});
    // eslint-disable-next-line @next/next/no-location-assign-relative-destination -- cần tải lại để bỏ trạng thái đăng nhập
    window.location.assign("/dang-nhap?daDoiMatKhau=1");
  }

  return (
    <div className="mt-6 grid gap-6 border-t border-[#D8E0EA] pt-4 md:grid-cols-2">
      <form onSubmit={luuLienHe} noValidate className="space-y-3">
        <h2 className="font-official text-lg font-bold">Thông tin liên hệ</h2>
        {daLuu && <Notice>{msg("MSG-I014")}</Notice>}
        {loiLienHe.chung && <Alert>{loiLienHe.chung}</Alert>}
        <Field
          label="Email"
          name="email"
          type="email"
          autoComplete="email"
          defaultValue={user.email ?? ""}
          error={loiLienHe.truong?.email}
        />
        <Field
          label="Số điện thoại"
          name="soDienThoai"
          inputMode="numeric"
          autoComplete="tel"
          defaultValue={user.soDienThoai ?? ""}
          error={loiLienHe.truong?.soDienThoai}
        />
        <Button type="submit" disabled={dangGui !== null}>
          Lưu thay đổi
        </Button>
      </form>
      <form onSubmit={doiMatKhau} noValidate className="space-y-3">
        <h2 className="font-official text-lg font-bold">Đổi mật khẩu</h2>
        {loiMatKhau.chung && <Alert>{loiMatKhau.chung}</Alert>}
        <Field
          label="Mật khẩu hiện tại"
          name="matKhauHienTai"
          type="password"
          autoComplete="current-password"
          error={loiMatKhau.truong?.matKhauHienTai}
        />
        <Field
          label="Mật khẩu mới"
          name="matKhauMoi"
          type="password"
          autoComplete="new-password"
          error={loiMatKhau.truong?.matKhauMoi}
        />
        <Field
          label="Xác nhận mật khẩu mới"
          name="xacNhanMatKhau"
          type="password"
          autoComplete="new-password"
          error={loiMatKhau.truong?.xacNhanMatKhau}
        />
        <Button type="submit" disabled={dangGui !== null}>
          Đổi mật khẩu
        </Button>
      </form>
    </div>
  );
}
