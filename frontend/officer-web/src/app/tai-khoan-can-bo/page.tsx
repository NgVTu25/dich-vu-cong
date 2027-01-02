/* Quản trị tài khoản cán bộ (SCR-OFF-014), chỉ ADMIN. */
"use client";

import { useEffect, useState } from "react";
import { ChiAdmin } from "@/components/ChiAdmin";
import { Pager } from "@/components/Pager";
import { Alert, Button, Field, Notice } from "@/components/ui";
import { ApiError } from "@/lib/api";
import { msg } from "@/lib/messages";
import { datLaiMatKhauCanBo, khoaCanBo, layDanhSachCanBo, moKhoaCanBo, taoCanBo } from "@/lib/tai-khoan-can-bo";
import type { KetQuaTrang, TaiKhoanCanBo } from "@/lib/types";

const NUT_PHU =
  "rounded border border-[#CBD5E1] bg-white px-3 py-1 text-sm font-medium text-[#172030] hover:bg-[#F1F5F9] disabled:opacity-50";

function thongBaoLoi(e: unknown): string {
  if (!(e instanceof ApiError)) return msg("MSG-E999");
  // 403 không có nội dung, màn hình tự chọn thông báo.
  return e.status === 403 ? msg("MSG-E027") : e.message;
}

export default function TrangTaiKhoanCanBo() {
  return (
    <ChiAdmin>
      <QuanTriCanBo />
    </ChiAdmin>
  );
}

type LoiTruong = Record<string, string>;

function QuanTriCanBo() {
  const [trang, setTrang] = useState(0);
  const [lanTai, setLanTai] = useState(0);
  const [duLieu, setDuLieu] = useState<KetQuaTrang<TaiKhoanCanBo> | null>(null);
  const [loiTai, setLoiTai] = useState<string | null>(null);
  const [thongBao, setThongBao] = useState<string | null>(null);
  const [loi, setLoi] = useState<string | null>(null);
  const [loiTruong, setLoiTruong] = useState<LoiTruong>({});
  const [datLai, setDatLai] = useState<TaiKhoanCanBo | null>(null);
  const [dangGui, setDangGui] = useState(false);

  useEffect(() => {
    let daHuy = false;
    layDanhSachCanBo(trang)
      .then((d) => {
        if (daHuy) return;
        setDuLieu(d);
        setLoiTai(null);
      })
      .catch((e) => !daHuy && setLoiTai(thongBaoLoi(e)));
    return () => {
      daHuy = true;
    };
  }, [trang, lanTai]);

  function xoaThongBao() {
    setThongBao(null);
    setLoi(null);
    setLoiTruong({});
  }

  /** Trả true khi thành công. Lỗi hay không đều tải lại vì danh sách có thể đã đổi. */
  async function thucHien(viec: () => Promise<void>, thanhCong: string) {
    xoaThongBao();
    setDangGui(true);
    try {
      await viec();
      setThongBao(thanhCong);
      return true;
    } catch (e) {
      if (e instanceof ApiError && e.fields) setLoiTruong(e.fields);
      setLoi(thongBaoLoi(e));
      return false;
    } finally {
      setDangGui(false);
      setLanTai((n) => n + 1);
    }
  }

  function xacNhanKhop(f: FormData) {
    if (f.get("matKhau") === f.get("xacNhan")) return true;
    xoaThongBao();
    setLoiTruong({ xacNhan: msg("MSG-E004") });
    return false;
  }

  async function tao(e: React.FormEvent<HTMLFormElement>) {
    e.preventDefault();
    const form = e.currentTarget;
    const f = new FormData(form);
    setDatLai(null);
    if (!xacNhanKhop(f)) return;
    const lay = (ten: string) => String(f.get(ten) ?? "");
    const than = { tenDangNhap: lay("tenDangNhap"), hoTen: lay("hoTen"), donVi: lay("donVi"), matKhau: lay("matKhau") };
    if (await thucHien(() => taoCanBo(than), msg("MSG-I025", than.tenDangNhap.trim().toLowerCase()))) {
      form.reset();
      setTrang(0);
    }
  }

  async function luuMatKhau(e: React.FormEvent<HTMLFormElement>, taiKhoan: TaiKhoanCanBo) {
    e.preventDefault();
    const f = new FormData(e.currentTarget);
    if (!xacNhanKhop(f)) return;
    const viec = () => datLaiMatKhauCanBo(taiKhoan.id, String(f.get("matKhau")));
    if (await thucHien(viec, msg("MSG-I028", taiKhoan.tenDangNhap))) setDatLai(null);
  }

  function doiKhoa(t: TaiKhoanCanBo) {
    xoaThongBao();
    setDatLai(null);
    if (t.trangThai === "LOCKED") return thucHien(() => moKhoaCanBo(t.id), msg("MSG-I027", t.tenDangNhap));
    if (window.confirm(msg("MSG-W007", t.tenDangNhap))) {
      return thucHien(() => khoaCanBo(t.id), msg("MSG-I026", t.tenDangNhap));
    }
  }

  // Lỗi trường thuộc form đang gửi: form đặt lại mật khẩu đang mở thì không hiện ở form tạo.
  const loiTao = datLai ? {} : loiTruong;
  const loiDatLai = datLai ? loiTruong : {};

  return (
    <section className="space-y-4">
      <div className="gov-sheet border-t-[3px] border-t-[#16325C] px-5 py-4">
        <h1 className="font-official text-2xl font-bold text-[#172030]">Tài khoản cán bộ</h1>
      </div>

      {thongBao && <Notice>{thongBao}</Notice>}
      {loi && <Alert>{loi}</Alert>}
      {loiTai && <Alert>{loiTai}</Alert>}

      <form onSubmit={tao} noValidate className="gov-sheet grid gap-3 p-5 sm:grid-cols-2" data-testid="create-form">
        <h2 className="font-semibold text-[#172030] sm:col-span-2">Tạo tài khoản</h2>
        <Field label="Tên đăng nhập" name="tenDangNhap" autoComplete="off" error={loiTao.tenDangNhap} />
        <Field label="Họ và tên" name="hoTen" autoComplete="off" error={loiTao.hoTen} />
        <Field label="Đơn vị" name="donVi" autoComplete="off" error={loiTao.donVi} />
        <span className="hidden sm:block" />
        <Field label="Mật khẩu" name="matKhau" type="password" autoComplete="new-password" error={loiTao.matKhau} />
        <Field
          label="Xác nhận mật khẩu"
          name="xacNhan"
          type="password"
          autoComplete="new-password"
          error={loiTao.xacNhan}
        />
        <div className="sm:col-span-2">
          <Button type="submit" disabled={dangGui}>
            Tạo tài khoản
          </Button>
        </div>
      </form>

      {datLai && (
        <form
          key={datLai.id}
          onSubmit={(e) => luuMatKhau(e, datLai)}
          noValidate
          className="gov-sheet grid gap-3 p-5 sm:grid-cols-2"
          data-testid="reset-form"
        >
          <h2 className="font-semibold text-[#172030] sm:col-span-2">Đặt lại mật khẩu: {datLai.tenDangNhap}</h2>
          <Field
            label="Mật khẩu mới"
            name="matKhau"
            type="password"
            autoComplete="new-password"
            autoFocus
            error={loiDatLai.matKhau}
          />
          <Field
            label="Xác nhận mật khẩu mới"
            name="xacNhan"
            type="password"
            autoComplete="new-password"
            error={loiDatLai.xacNhan}
          />
          <div className="flex gap-3 sm:col-span-2">
            <Button type="submit" disabled={dangGui}>
              Lưu mật khẩu
            </Button>
            <button
              type="button"
              className={NUT_PHU}
              disabled={dangGui}
              onClick={() => {
                xoaThongBao();
                setDatLai(null);
              }}
            >
              Hủy
            </button>
          </div>
        </form>
      )}

      {!duLieu && !loiTai && (
        <p role="status" className="gov-sheet p-5 text-sm text-[#475569]">
          Đang tải...
        </p>
      )}
      {duLieu && duLieu.danhSach.length === 0 && (
        <p className="gov-sheet p-5 text-sm text-[#475569]">Không có tài khoản.</p>
      )}
      {duLieu && duLieu.danhSach.length > 0 && (
        <div className="gov-sheet overflow-x-auto">
          <table className="w-full text-sm">
            <thead className="border-b border-[#D8E0EA] bg-[#F1F5F9] text-left text-xs font-bold uppercase tracking-wide text-[#475569]">
              <tr>
                <th className="px-4 py-2.5">Tên đăng nhập</th>
                <th className="px-4 py-2.5">Họ và tên</th>
                <th className="px-4 py-2.5">Đơn vị</th>
                <th className="px-4 py-2.5">Trạng thái</th>
                <th className="px-4 py-2.5">Thao tác</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-[#D8E0EA]">
              {duLieu.danhSach.map((t) => (
                <tr key={t.id} data-testid="officer-row">
                  <td className="px-4 py-2.5 font-mono">{t.tenDangNhap}</td>
                  <td className="px-4 py-2.5 font-medium">{t.hoTen}</td>
                  <td className="px-4 py-2.5">{t.donVi || "—"}</td>
                  <td className="px-4 py-2.5 whitespace-nowrap">
                    {t.trangThai === "LOCKED" ? "Đã khóa" : "Đang hoạt động"}
                  </td>
                  <td className="px-4 py-2.5 whitespace-nowrap">
                    <div className="flex gap-2">
                      <button type="button" className={NUT_PHU} disabled={dangGui} onClick={() => doiKhoa(t)}>
                        {t.trangThai === "LOCKED" ? "Mở khóa" : "Khóa"}
                      </button>
                      <button
                        type="button"
                        className={NUT_PHU}
                        disabled={dangGui}
                        onClick={() => {
                          xoaThongBao();
                          setDatLai(t);
                        }}
                      >
                        Đặt lại mật khẩu
                      </button>
                    </div>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      {duLieu && <Pager page={trang} totalPages={duLieu.tongSoTrang} onChange={setTrang} />}
    </section>
  );
}
