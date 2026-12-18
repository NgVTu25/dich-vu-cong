/*
 * SCR-OFF-005 – thông tin đăng ký, dữ liệu dân cư tương ứng, bảng đối chiếu, [Duyệt] / [Từ chối] (DD-SCR-OFF-005).
 * 409 MSG-E019 (cán bộ khác đã xử lý) → hiện thông báo và tải lại.
 */
"use client";

import Link from "next/link";
import { use, useCallback, useEffect, useState } from "react";
import { ACCOUNT_STATUS_LABEL } from "@/components/AccountStatus";
import { useRequireAuth } from "@/components/AuthProvider";
import { Alert, Button, Notice } from "@/components/ui";
import { VerificationSummaryLine, VerificationTable } from "@/components/VerificationTable";
import { getAccount, reviewAccount } from "@/lib/accounts";
import { ApiError } from "@/lib/api";
import { formatDate, formatDateTime } from "@/lib/format";
import { msg } from "@/lib/messages";
import type { AccountDetail } from "@/lib/types";

const GENDER: Record<string, string> = { NAM: "Nam", NU: "Nữ", KHAC: "Khác" };
const NOTE_MAX = 500;

function errorText(e: unknown) {
  return e instanceof ApiError ? e.message : msg("MSG-E999");
}

function Row({ label, children }: { label: string; children: React.ReactNode }) {
  return (
    <>
      <dt className="font-medium text-gray-500">{label}</dt>
      <dd>{children || "—"}</dd>
    </>
  );
}

export function AccountReview({ params }: { params: Promise<{ id: string }> }) {
  const { id } = use(params);
  const { user } = useRequireAuth();
  const [detail, setDetail] = useState<AccountDetail | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [note, setNote] = useState("");
  const [noteError, setNoteError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  const load = useCallback(() => getAccount(id).then(setDetail), [id]);

  useEffect(() => {
    if (!user) return;
    load().catch((e) => setError(errorText(e)));
  }, [user, load]);

  async function send(decision: "APPROVE" | "REJECT") {
    setError(null);
    setNotice(null);
    setNoteError(null);
    if (decision === "REJECT") {
      const trimmed = note.trim();
      if (!trimmed) return setNoteError(msg("MSG-E001", "Lý do từ chối"));
      if (trimmed.length > NOTE_MAX) return setNoteError(msg("MSG-E007", "Lý do", NOTE_MAX));
    }
    if (!window.confirm(decision === "APPROVE" ? "Duyệt tài khoản này?" : "Từ chối tài khoản này?")) return;
    setBusy(true);
    try {
      const updated = await reviewAccount(id, decision, decision === "REJECT" ? note.trim() : undefined);
      setDetail(updated);
      setNotice(msg(decision === "APPROVE" ? "MSG-I006" : "MSG-I007"));
    } catch (e) {
      if (e instanceof ApiError && e.fields?.note) {
        setNoteError(e.fields.note);
      } else {
        setError(errorText(e));
        if (e instanceof ApiError && e.status === 409) await load().catch(() => undefined);
      }
    } finally {
      setBusy(false);
    }
  }

  const back = (
    <Link href="/tai-khoan" className="inline-block text-sm font-medium text-[#16325C] hover:underline">
      ← Danh sách tài khoản
    </Link>
  );

  if (!user) return <p className="text-sm text-[#475569]">Đang tải...</p>;
  if (!detail) {
    return error ? (
      <div className="space-y-3">
        {back}
        <Alert>{error}</Alert>
      </div>
    ) : (
      <p className="text-sm text-[#475569]">Đang tải...</p>
    );
  }

  const { account: a, registry: r } = detail;
  const head =
    r && (!r.householdHeadCitizenId || r.householdHeadCitizenId === r.citizenId)
      ? "Đứng tên chủ hộ"
      : r
        ? `${r.householdHeadName ?? ""} (${r.householdHeadCitizenId})`
        : "";

  return (
    <article className="space-y-5">
      {back}
      <div className="gov-sheet border-t-[3px] border-t-[#16325C] p-5">
        <h1 className="font-official text-2xl font-bold text-[#172030]">Duyệt tài khoản: {a.fullName}</h1>
      </div>
      {notice && <Notice>{notice}</Notice>}
      {error && <Alert>{error}</Alert>}

      <section className="gov-sheet p-5">
        <h2 className="mb-3 border-l-3 border-l-[#16325C] pl-2.5 text-base font-bold text-[#16325C]">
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
            <span data-testid="account-status" className="font-semibold">{ACCOUNT_STATUS_LABEL[a.status]}</span>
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
        <h2 className="mb-3 border-l-3 border-l-[#16325C] pl-2.5 text-base font-bold text-[#16325C]">
          Dữ liệu dân cư
        </h2>
        {r ? (
          <dl className="grid gap-x-6 gap-y-2 text-sm md:grid-cols-[180px_1fr]">
            <Row label="Họ tên">{r.fullName}</Row>
            <Row label="Ngày sinh">{formatDate(r.dateOfBirth)}</Row>
            <Row label="Giới tính">{r.gender ? GENDER[r.gender] ?? r.gender : ""}</Row>
            <Row label="Quê quán">{r.placeOfOrigin}</Row>
            <Row label="Thường trú">{r.permanentAddress}</Row>
            <Row label="Nơi ở hiện tại">{r.currentAddress}</Row>
            <Row label="Chủ hộ">{head}</Row>
            <Row label="Quan hệ với chủ hộ">{r.relationToHead}</Row>
          </dl>
        ) : (
          <p className="rounded border border-[#FDE68A] bg-[#FEFCE8] px-3 py-2 text-sm text-[#92400E]">
            {msg("MSG-I004", "số CCCD này")}
          </p>
        )}
      </section>

      <section className="gov-sheet space-y-3 p-5">
        <h2 className="border-l-3 border-l-[#16325C] pl-2.5 text-base font-bold text-[#16325C]">
          Đối chiếu thông tin đăng ký với dữ liệu dân cư
        </h2>
        <VerificationSummaryLine summary={detail.summary} />
        <VerificationTable items={detail.items} />
      </section>

      {a.status === "PENDING" && (
        <section className="gov-sheet space-y-4 border-t-[3px] border-t-[#D4A017] p-5" data-testid="review-actions">
          <h2 className="text-base font-bold text-[#172030]">Quyết định phê duyệt tài khoản</h2>
          {detail.basicInfoMatched === false && (
            <Alert>
              <span data-testid="basic-info-mismatch-warning">
                {msg("MSG-E021", (detail.basicInfoMismatches ?? []).join(", "))} Vui lòng kiểm tra hoặc từ chối tài khoản.
              </span>
            </Alert>
          )}
          <label className="block text-sm">
            <span className="mb-1 block font-semibold text-[#1E293B]">Lý do từ chối</span>
            <textarea
              name="note"
              rows={3}
              value={note}
              onChange={(e) => setNote(e.target.value)}
              aria-invalid={noteError ? true : undefined}
              className={`w-full rounded border px-3 py-2 outline-none focus:border-[#16325C] ${
                noteError ? "border-[#B91C1C]" : "border-[#CBD5E1]"
              }`}
            />
            {noteError && (
              <span className="mt-1 block text-xs font-medium text-[#B91C1C]" data-testid="note-error">
                {noteError}
              </span>
            )}
          </label>
          <div className="flex flex-wrap gap-3">
            <Button
              type="button"
              data-testid="btn-approve"
              disabled={busy || detail.basicInfoMatched === false}
              onClick={() => send("APPROVE")}
            >
              Duyệt
            </Button>
            <button
              type="button"
              disabled={busy}
              onClick={() => send("REJECT")}
              className="rounded border border-[#A61C1C] bg-white px-4 py-2 text-sm font-semibold text-[#A61C1C] transition-colors hover:bg-[#FEF2F2] disabled:opacity-60"
            >
              Từ chối
            </button>
          </div>
        </section>
      )}
    </article>
  );
}
