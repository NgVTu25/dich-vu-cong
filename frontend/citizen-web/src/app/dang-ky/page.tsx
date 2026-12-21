/* Trang đăng ký tài khoản công dân (POST /api/auth/register). */
"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useCallback, useEffect, useRef, useState } from "react";
import { api, ApiError } from "@/lib/api";
import { msg } from "@/lib/messages";
import { fetchProvinces, fetchWards, type Place } from "@/lib/provinces";
import { Alert, Button, Field, SelectField } from "@/components/ui";

type Errors = Partial<Record<string, string>>;
const FIELD_ORDER = ["fullName", "citizenId", "phone", "email", "password", "confirmPassword", "provinceCode", "wardCode", "addressDetail"];

function validate(v: Record<string, string>, province: Place | null, ward: Place | null): Errors {
  const e: Errors = {};
  const req = (k: string, label: string) => !v[k] && (e[k] = msg("MSG-E001", label));
  if (!req("fullName", "Họ và tên") && v.fullName.length > 150) e.fullName = msg("MSG-E007", "Họ và tên", 150);
  if (!req("citizenId", "Số CCCD") && !/^[0-9]{12}$/.test(v.citizenId)) e.citizenId = msg("MSG-E002", "Số CCCD");
  if (!req("phone", "Số điện thoại") && !/^0[0-9]{9}$/.test(v.phone)) e.phone = msg("MSG-E002", "Số điện thoại");
  if (!req("email", "Email")) {
    if (v.email.length > 150) e.email = msg("MSG-E007", "Email", 150);
    else if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(v.email)) e.email = msg("MSG-E002", "Email");
  }
  if (!req("password", "Mật khẩu") && !/^(?=.*[a-z])(?=.*[A-Z])(?=.*[0-9]).{8,72}$/.test(v.password)) e.password = msg("MSG-E003");
  if (!req("confirmPassword", "Xác nhận mật khẩu") && v.confirmPassword !== v.password) e.confirmPassword = msg("MSG-E004");
  if (!province) e.provinceCode = msg("MSG-E008", "Tỉnh/Thành phố");
  if (!ward) e.wardCode = msg("MSG-E008", "Phường/Xã");
  if (!req("addressDetail", "Địa chỉ chi tiết") && v.addressDetail.length > 255) e.addressDetail = msg("MSG-E007", "Địa chỉ chi tiết", 255);
  return e;
}

export default function RegisterPage() {
  const router = useRouter();
  const [errors, setErrors] = useState<Errors>({});
  const [formError, setFormError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);
  const [provinces, setProvinces] = useState<Place[]>([]);
  const [provincesError, setProvincesError] = useState(false);
  const [province, setProvince] = useState<Place | null>(null);
  const [wards, setWards] = useState<Place[]>([]);
  const [wardsLoaded, setWardsLoaded] = useState(false);
  const [wardsError, setWardsError] = useState(false);
  const [ward, setWard] = useState<Place | null>(null);
  const latestProvince = useRef<number | null>(null);

  const loadProvinces = useCallback(() => {
    fetchProvinces().then(
      (list) => { setProvinces(list); setProvincesError(false); },
      () => setProvincesError(true),
    );
  }, []);
  useEffect(() => { loadProvinces(); }, [loadProvinces]);

  const loadWards = useCallback((code: number) => {
    fetchWards(code).then(
      (list) => {
        if (latestProvince.current !== code) return;
        setWards(list); setWardsLoaded(true); setWardsError(false);
      },
      () => { if (latestProvince.current === code) setWardsError(true); },
    );
  }, []);

  function onProvinceChange(raw: string) {
    const next = provinces.find((p) => String(p.code) === raw) ?? null;
    latestProvince.current = next?.code ?? null;
    setProvince(next); setWard(null); setWards([]); setWardsLoaded(false); setWardsError(false);
    if (next) loadWards(next.code);
  }

  async function onSubmit(e: React.FormEvent<HTMLFormElement>) {
    e.preventDefault();
    const form = e.currentTarget;
    const fd = new FormData(form);
    const v = Object.fromEntries(FIELD_ORDER.map((k) => {
      const s = String(fd.get(k) ?? "");
      return [k, k === "password" || k === "confirmPassword" ? s : s.trim()];
    }));
    const clientErrors = validate(v, province, ward);
    if (Object.keys(clientErrors).length > 0) {
      setErrors(clientErrors); setFormError(null);
      const first = FIELD_ORDER.find((k) => clientErrors[k]);
      if (first) (form.elements.namedItem(first) as HTMLElement | null)?.focus();
      return;
    }
    setSubmitting(true); setErrors({}); setFormError(null);
    try {
      await api("/api/auth/register", {
        method: "POST",
        body: JSON.stringify({
          fullName: v.fullName, citizenId: v.citizenId, phone: v.phone, email: v.email.toLowerCase(),
          password: v.password, provinceCode: province!.code, provinceName: province!.name,
          wardCode: ward!.code, wardName: ward!.name, addressDetail: v.addressDetail,
        }),
      });
      router.push("/dang-nhap?registered=1");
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
          <h2 className="border-b border-[#E2DCD0] pb-1.5 text-xs font-bold uppercase tracking-wide text-[#7A1111]">1. Thông tin định danh & liên hệ</h2>
          <Field label="Họ và tên" name="fullName" autoComplete="name" error={errors.fullName} />
          <Field label="Số CCCD" name="citizenId" inputMode="numeric" error={errors.citizenId} />
          <div className="grid gap-3 sm:grid-cols-2">
            <Field label="Số điện thoại" name="phone" type="tel" autoComplete="tel" error={errors.phone} />
            <Field label="Email" name="email" type="email" autoComplete="email" error={errors.email} />
          </div>
        </div>
        <div className="space-y-3 rounded border border-[#E2DCD0] bg-[#FAF7F2] p-4">
          <h2 className="border-b border-[#E2DCD0] pb-1.5 text-xs font-bold uppercase tracking-wide text-[#7A1111]">2. Địa chỉ cư trú hiện tại</h2>
          <div className="grid gap-3 sm:grid-cols-2">
            <SelectField label="Tỉnh/Thành phố" name="provinceCode" value={province?.code ?? ""}
                         onChange={(e) => onProvinceChange(e.target.value)} error={errors.provinceCode}>
              <option value="">-- Chọn Tỉnh/Thành phố --</option>
              {provinces.map((p) => <option key={p.code} value={p.code}>{p.name}</option>)}
            </SelectField>
            <SelectField label="Phường/Xã" name="wardCode" value={ward?.code ?? ""} disabled={!wardsLoaded}
                         onChange={(e) => setWard(wards.find((w) => String(w.code) === e.target.value) ?? null)} error={errors.wardCode}>
              <option value="">-- Chọn Phường/Xã --</option>
              {wards.map((w) => <option key={w.code} value={w.code}>{w.name}</option>)}
            </SelectField>
          </div>
          {provincesError && <LoadError message={msg("MSG-E009", "Tỉnh/Thành phố")} onRetry={loadProvinces} />}
          {wardsError && province && <LoadError message={msg("MSG-E009", "Phường/Xã")} onRetry={() => loadWards(province.code)} />}
          <Field label="Địa chỉ chi tiết" name="addressDetail" placeholder="Số nhà, đường, thôn/tổ" autoComplete="street-address" error={errors.addressDetail} />
        </div>
        <div className="space-y-3 rounded border border-[#E2DCD0] bg-[#FAF7F2] p-4">
          <h2 className="border-b border-[#E2DCD0] pb-1.5 text-xs font-bold uppercase tracking-wide text-[#7A1111]">3. Bảo mật tài khoản</h2>
          <div className="grid gap-3 sm:grid-cols-2">
            <Field label="Mật khẩu" name="password" type="password" autoComplete="new-password" error={errors.password} />
            <Field label="Xác nhận mật khẩu" name="confirmPassword" type="password" autoComplete="new-password" error={errors.confirmPassword} />
          </div>
        </div>
        <Button type="submit" disabled={submitting} className="w-full">{submitting ? "Đang xử lý..." : "Đăng ký"}</Button>
      </form>
      <p className="mt-5 border-t border-[#EFECE6] pt-4 text-center text-sm text-[#57534E]">
        Đã có tài khoản? <Link href="/dang-nhap" className="font-semibold text-[#A61C1C] hover:underline">Đăng nhập ngay</Link>
      </p>
    </div>
  );
}

function LoadError({ message, onRetry }: { message: string; onRetry: () => void }) {
  return (
    <p className="flex items-center gap-2 text-xs text-red-600">
      {message} <button type="button" onClick={onRetry} className="underline">Thử lại</button>
    </p>
  );
}
