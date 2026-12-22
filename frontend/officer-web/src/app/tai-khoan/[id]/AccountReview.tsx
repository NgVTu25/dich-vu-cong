/* Màn hình chi tiết đối chiếu dân cư của tài khoản người dân (SCR-OFF-005). */
"use client";

import Link from "next/link";
import { use, useEffect, useState } from "react";
import { useRequireAuth } from "@/components/AuthProvider";
import { Alert } from "@/components/ui";
import { VerificationSummaryLine, VerificationTable } from "@/components/VerificationTable";
import { ACCOUNT_STATUS_LABEL, getAccount } from "@/lib/accounts";
import { ApiError } from "@/lib/api";
import { formatDate, formatDateTime } from "@/lib/format";
import { msg } from "@/lib/messages";
import type { AccountDetail } from "@/lib/types";

const GENDER: Record<string, string> = { NAM: "Nam", NU: "Nữ", KHAC: "Khác" };
const RELATION: Record<string, string> = {
  CHU_HO: "Chủ hộ",
  VO_CHONG: "Vợ/chồng",
  CON: "Con",
  BO_ME: "Bố/mẹ",
  ANH_CHI_EM: "Anh/chị/em",
  ONG_BA: "Ông/bà",
  CHAU: "Cháu",
  O_THUE_NHO: "Ở thuê/ở nhờ",
  KHAC: "Khác",
};

function errorText(err: unknown): string {
  return err instanceof ApiError ? err.message : msg("MSG-E999");
}

function Row({ label, children }: { label: string; children: React.ReactNode }) {
  return (
    <>
      <dt className="font-medium text-[#475569]">{label}</dt>
      <dd className="text-[#172030]">{children || "—"}</dd>
    </>
  );
}

type LoadedDetail = {
  id: string;
  detail: AccountDetail | null;
  loadError: string | null;
};

export function AccountReview({ params }: { params: Promise<{ id: string }> }) {
  const { id } = use(params);
  const user = useRequireAuth();
  const [loaded, setLoaded] = useState<LoadedDetail | null>(null);

  useEffect(() => {
    if (!user) return;
    let cancelled = false;
    getAccount(id)
      .then((detail) => {
        if (!cancelled) setLoaded({ id, detail, loadError: null });
      })
      .catch((e) => {
        if (!cancelled) setLoaded({ id, detail: null, loadError: errorText(e) });
      });
    return () => {
      cancelled = true;
    };
  }, [user, id]);

  const current = loaded?.id === id ? loaded : null;
  const detail = current?.detail ?? null;
  const loadError = current?.loadError ?? null;

  const backLink = (
    <Link href="/tai-khoan" className="inline-block text-sm font-medium text-[#16325C] hover:underline">
      ← Danh sách tài khoản
    </Link>
  );

  if (!user) {
    return (
      <p role="status" className="text-sm text-[#475569]">
        Đang tải...
      </p>
    );
  }

  if (!detail) {
    return loadError ? (
      <div className="space-y-3">
        {backLink}
        <Alert>{loadError}</Alert>
      </div>
    ) : (
      <p role="status" className="text-sm text-[#475569]">
        Đang tải...
      </p>
    );
  }

  const { account: a, registry: r } = detail;
  const head = !r?.householdHeadCitizenId
    ? ""
    : r.householdHeadCitizenId === r.citizenId
      ? "Đứng tên chủ hộ"
      : `${r.householdHeadName ?? ""} (${r.householdHeadCitizenId})`.trim();

  return (
    <article className="space-y-5">
      {backLink}
      <div className="gov-sheet border-t-[3px] border-t-[#16325C] p-5">
        <h1 className="font-official text-2xl font-bold text-[#172030]">Tài khoản: {a.fullName}</h1>
      </div>

      <section className="gov-sheet p-5">
        <h2 className="mb-3 border-l-4 border-l-[#16325C] pl-2.5 text-base font-bold text-[#16325C]">
          Thông tin đăng ký
        </h2>
        <dl className="grid gap-x-6 gap-y-2 text-sm md:grid-cols-[180px_1fr]" data-testid="account-info">
          <Row label="Họ tên">{a.fullName}</Row>
          <Row label="Số CCCD">{a.citizenId}</Row>
          <Row label="Điện thoại">{a.phone}</Row>
          <Row label="Email">{a.email}</Row>
          <Row label="Địa chỉ liên hệ">{[a.addressDetail, a.wardName, a.provinceName].filter(Boolean).join(", ")}</Row>
          <Row label="Ngày đăng ký">{formatDateTime(a.createdAt)}</Row>
          <Row label="Trạng thái">
            <span data-testid="account-status" className="font-semibold">
              {ACCOUNT_STATUS_LABEL[a.status]}
            </span>
          </Row>
          {a.status !== "PENDING" && (
            <>
              <Row label="Người duyệt">{a.reviewedByName}</Row>
              <Row label="Thời điểm duyệt">{formatDateTime(a.reviewedAt)}</Row>
              <Row label="Lý do / ghi chú">{a.reviewNote}</Row>
            </>
          )}
        </dl>
      </section>

      <section className="gov-sheet p-5" data-testid="registry-info">
        <h2 className="mb-3 border-l-4 border-l-[#16325C] pl-2.5 text-base font-bold text-[#16325C]">
          Dữ liệu dân cư
        </h2>
        {r ? (
          <dl className="grid gap-x-6 gap-y-2 text-sm md:grid-cols-[180px_1fr]">
            <Row label="Họ tên">{r.fullName}</Row>
            <Row label="Ngày sinh">{formatDate(r.dateOfBirth)}</Row>
            <Row label="Giới tính">{r.gender ? (GENDER[r.gender] ?? r.gender) : ""}</Row>
            <Row label="Quê quán">{r.placeOfOrigin}</Row>
            <Row label="Thường trú">{r.permanentAddress}</Row>
            <Row label="Nơi ở hiện tại">{r.currentAddress}</Row>
            <Row label="Chủ hộ">{head}</Row>
            <Row label="Quan hệ với chủ hộ">{r.relationToHead ? (RELATION[r.relationToHead] ?? r.relationToHead) : ""}</Row>
          </dl>
        ) : (
          <p role="status" className="rounded border border-[#FDE68A] bg-[#FEFCE8] px-3.5 py-2.5 text-sm text-[#92400E]">
            {msg("MSG-I004", "số CCCD này")}
          </p>
        )}
      </section>

      <section className="gov-sheet space-y-3 p-5">
        <h2 className="border-l-4 border-l-[#16325C] pl-2.5 text-base font-bold text-[#16325C]">
          Đối chiếu thông tin đăng ký với dữ liệu dân cư
        </h2>
        <VerificationSummaryLine summary={detail.summary} />
        <VerificationTable items={detail.items} />
      </section>
    </article>
  );
}
