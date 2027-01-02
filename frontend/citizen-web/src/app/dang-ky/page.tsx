/* Trang đăng ký tài khoản công dân (POST /api/xac-thuc/dang-ky). */
"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useCallback, useEffect, useRef, useState } from "react";
import { z } from "zod";
import { api, ApiError } from "@/lib/api";
import { msg } from "@/lib/messages";
import { layDanhSachTinh, layDanhSachXa, type DonViHanhChinh } from "@/lib/tinh-thanh";
import { Alert, Button, Field, SelectField } from "@/components/ui";

type Errors = Partial<Record<string, string>>;

const LABELS = {
  hoTen: "Họ và tên",
  soCccd: "Số CCCD",
  soDienThoai: "Số điện thoại",
  email: "Email",
  matKhau: "Mật khẩu",
  xacNhanMatKhau: "Xác nhận mật khẩu",
  maTinh: "Tỉnh/Thành phố",
  maXa: "Phường/Xã",
  diaChiChiTiet: "Địa chỉ chi tiết",
};
const FIELD_ORDER = Object.keys(LABELS);

const required = (label: string) => z.string().min(1, msg("MSG-E001", label));
const limited = (label: string, max: number) => required(label).max(max, msg("MSG-E007", label, max));
const formatted = (label: string, pattern: RegExp) => required(label).regex(pattern, msg("MSG-E002", label));
const chosen = (label: string) => z.string().min(1, msg("MSG-E008", label));

const SCHEMA = z
  .object({
    hoTen: limited(LABELS.hoTen, 150),
    soCccd: formatted(LABELS.soCccd, /^[0-9]{12}$/),
    soDienThoai: formatted(LABELS.soDienThoai, /^0[0-9]{9}$/),
    email: limited(LABELS.email, 150).regex(/^[^\s@]+@[^\s@]+\.[^\s@]+$/, msg("MSG-E002", LABELS.email)),
    matKhau: required(LABELS.matKhau).regex(/^(?=.*[a-z])(?=.*[A-Z])(?=.*[0-9])[ -~]{8,72}$/, msg("MSG-E003")),
    xacNhanMatKhau: required(LABELS.xacNhanMatKhau),
    maTinh: chosen(LABELS.maTinh),
    maXa: chosen(LABELS.maXa),
    diaChiChiTiet: limited(LABELS.diaChiChiTiet, 255),
  })
  .refine((v) => !v.xacNhanMatKhau || v.xacNhanMatKhau === v.matKhau, {
    path: ["xacNhanMatKhau"],
    error: msg("MSG-E004"),
  });

function validate(v: Record<string, string>): Errors {
  const e: Errors = {};
  for (const { path, message } of SCHEMA.safeParse(v).error?.issues ?? []) e[String(path[0])] ??= message;
  return e;
}

export default function TrangDangKy() {
  const router = useRouter();
  const [errors, setErrors] = useState<Errors>({});
  const [formError, setFormError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);
  const [danhSachTinh, setDanhSachTinh] = useState<DonViHanhChinh[]>([]);
  const [loiTaiTinh, setLoiTaiTinh] = useState(false);
  const [tinh, setTinh] = useState<DonViHanhChinh | null>(null);
  const [danhSachXa, setDanhSachXa] = useState<DonViHanhChinh[]>([]);
  const [daTaiXa, setDaTaiXa] = useState(false);
  const [loiTaiXa, setLoiTaiXa] = useState(false);
  const [xa, setXa] = useState<DonViHanhChinh | null>(null);
  const tinhMoiNhat = useRef<number | null>(null);

  const taiDanhSachTinh = useCallback(() => {
    layDanhSachTinh().then(
      (list) => {
        setDanhSachTinh(list);
        setLoiTaiTinh(false);
      },
      () => setLoiTaiTinh(true),
    );
  }, []);
  useEffect(() => {
    taiDanhSachTinh();
  }, [taiDanhSachTinh]);

  const taiDanhSachXa = useCallback((maTinh: number) => {
    layDanhSachXa(maTinh).then(
      (list) => {
        if (tinhMoiNhat.current !== maTinh) return;
        setDanhSachXa(list);
        setDaTaiXa(true);
        setLoiTaiXa(false);
      },
      () => {
        if (tinhMoiNhat.current === maTinh) setLoiTaiXa(true);
      },
    );
  }, []);

  function doiTinh(raw: string) {
    const next = danhSachTinh.find((p) => String(p.code) === raw) ?? null;
    tinhMoiNhat.current = next?.code ?? null;
    setTinh(next);
    setXa(null);
    setDanhSachXa([]);
    setDaTaiXa(false);
    setLoiTaiXa(false);
    if (next) taiDanhSachXa(next.code);
  }

  async function onSubmit(e: React.FormEvent<HTMLFormElement>) {
    e.preventDefault();
    const form = e.currentTarget;
    const fd = new FormData(form);
    const v = Object.fromEntries(
      FIELD_ORDER.map((k) => {
        const s = String(fd.get(k) ?? "");
        return [k, k === "matKhau" || k === "xacNhanMatKhau" ? s : s.trim()];
      }),
    );
    const clientErrors = validate(v);
    if (Object.keys(clientErrors).length > 0) {
      setErrors(clientErrors);
      setFormError(null);
      const first = FIELD_ORDER.find((k) => clientErrors[k]);
      if (first) (form.elements.namedItem(first) as HTMLElement | null)?.focus();
      return;
    }
    setSubmitting(true);
    setErrors({});
    setFormError(null);
    try {
      await api("/api/xac-thuc/dang-ky", {
        method: "POST",
        body: JSON.stringify({
          hoTen: v.hoTen,
          soCccd: v.soCccd,
          soDienThoai: v.soDienThoai,
          email: v.email.toLowerCase(),
          matKhau: v.matKhau,
          maTinh: tinh!.code,
          tenTinh: tinh!.name,
          maXa: xa!.code,
          tenXa: xa!.name,
          diaChiChiTiet: v.diaChiChiTiet,
        }),
      });
      router.push("/dang-nhap?daDangKy=1");
      return;
    } catch (err) {
      if (err instanceof ApiError && err.fields) setErrors(err.fields);
      else if (err instanceof ApiError) setFormError(err.message);
      else setFormError(msg("MSG-E999"));
    }
    setSubmitting(false);
  }

  return (
    <div className="mx-auto max-w-xl gov-sheet border-t-[3px] border-t-[#A61C1C] p-6 sm:p-7">
      <div className="mb-5 border-b border-[#E2DCD0] pb-4">
        <p className="text-[11px] font-semibold uppercase tracking-wider text-[#8B1515]">Đăng ký công dân trực tuyến</p>
        <h1 className="font-official mt-1 text-2xl font-bold text-[#1C1917]">Đăng ký tài khoản</h1>
        <p className="mt-1 text-xs text-[#57534E]">Tài khoản sẽ được cán bộ kiểm tra, phê duyệt trước khi đăng nhập.</p>
      </div>
      <form onSubmit={onSubmit} className="space-y-4" noValidate>
        {formError && <Alert>{formError}</Alert>}
        <div className="space-y-3 rounded border border-[#E2DCD0] bg-[#FAF7F2] p-4">
          <h2 className="border-b border-[#E2DCD0] pb-1.5 text-xs font-bold uppercase tracking-wide text-[#7A1111]">
            1. Thông tin định danh & liên hệ
          </h2>
          <Field label={LABELS.hoTen} name="hoTen" autoComplete="name" error={errors.hoTen} />
          <Field label={LABELS.soCccd} name="soCccd" inputMode="numeric" error={errors.soCccd} />
          <div className="grid gap-3 sm:grid-cols-2">
            <Field
              label={LABELS.soDienThoai}
              name="soDienThoai"
              type="tel"
              autoComplete="tel"
              error={errors.soDienThoai}
            />
            <Field label={LABELS.email} name="email" type="email" autoComplete="email" error={errors.email} />
          </div>
        </div>
        <div className="space-y-3 rounded border border-[#E2DCD0] bg-[#FAF7F2] p-4">
          <h2 className="border-b border-[#E2DCD0] pb-1.5 text-xs font-bold uppercase tracking-wide text-[#7A1111]">
            2. Địa chỉ cư trú hiện tại
          </h2>
          <div className="grid gap-3 sm:grid-cols-2">
            <SelectField
              label={LABELS.maTinh}
              name="maTinh"
              value={tinh?.code ?? ""}
              onChange={(e) => doiTinh(e.target.value)}
              error={errors.maTinh}
            >
              <option value="">-- Chọn Tỉnh/Thành phố --</option>
              {danhSachTinh.map((p) => (
                <option key={p.code} value={p.code}>
                  {p.name}
                </option>
              ))}
            </SelectField>
            <SelectField
              label={LABELS.maXa}
              name="maXa"
              value={xa?.code ?? ""}
              disabled={!daTaiXa}
              onChange={(e) => setXa(danhSachXa.find((w) => String(w.code) === e.target.value) ?? null)}
              error={errors.maXa}
            >
              <option value="">-- Chọn Phường/Xã --</option>
              {danhSachXa.map((w) => (
                <option key={w.code} value={w.code}>
                  {w.name}
                </option>
              ))}
            </SelectField>
          </div>
          {loiTaiTinh && <LoadError message={msg("MSG-E009", LABELS.maTinh)} onRetry={taiDanhSachTinh} />}
          {loiTaiXa && tinh && (
            <LoadError message={msg("MSG-E009", LABELS.maXa)} onRetry={() => taiDanhSachXa(tinh.code)} />
          )}
          <Field
            label={LABELS.diaChiChiTiet}
            name="diaChiChiTiet"
            placeholder="Số nhà, đường, thôn/tổ"
            autoComplete="street-address"
            error={errors.diaChiChiTiet}
          />
        </div>
        <div className="space-y-3 rounded border border-[#E2DCD0] bg-[#FAF7F2] p-4">
          <h2 className="border-b border-[#E2DCD0] pb-1.5 text-xs font-bold uppercase tracking-wide text-[#7A1111]">
            3. Bảo mật tài khoản
          </h2>
          <div className="grid gap-3 sm:grid-cols-2">
            <Field
              label={LABELS.matKhau}
              name="matKhau"
              type="password"
              autoComplete="new-password"
              error={errors.matKhau}
            />
            <Field
              label={LABELS.xacNhanMatKhau}
              name="xacNhanMatKhau"
              type="password"
              autoComplete="new-password"
              error={errors.xacNhanMatKhau}
            />
          </div>
        </div>
        <Button type="submit" disabled={submitting} className="w-full">
          {submitting ? "Đang xử lý..." : "Đăng ký"}
        </Button>
      </form>
      <p className="mt-5 border-t border-[#EFECE6] pt-4 text-center text-sm text-[#57534E]">
        Đã có tài khoản?{" "}
        <Link href="/dang-nhap" className="font-semibold text-[#A61C1C] hover:underline">
          Đăng nhập ngay
        </Link>
      </p>
    </div>
  );
}

function LoadError({ message, onRetry }: { message: string; onRetry: () => void }) {
  return (
    <p className="flex items-center gap-2 text-xs text-red-600">
      {message}{" "}
      <button type="button" onClick={onRetry} className="underline">
        Thử lại
      </button>
    </p>
  );
}
