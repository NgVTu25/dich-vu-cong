/* Màn hình chi tiết đối chiếu dân cư và phê duyệt tài khoản người dân (SCR-OFF-005). */
"use client";

import Link from "next/link";
import { use, useEffect, useState } from "react";
import { useRequireAuth } from "@/components/AuthProvider";
import { Alert, Button, Notice } from "@/components/ui";
import { VerificationSummaryLine, VerificationTable } from "@/components/VerificationTable";
import { ACCOUNT_STATUS_LABEL, getAccount, reviewAccount } from "@/lib/accounts";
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
const NOTE_MAX = 500;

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
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [note, setNote] = useState("");
  const [noteError, setNoteError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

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

  async function send(decision: "APPROVE" | "REJECT") {
    if (busy || !detail) return;
    if (decision === "APPROVE" && !detail.basicInfoMatched) return;

    const trimmed = note.trim();
    if (decision === "REJECT") {
      setError(null);
      setNotice(null);
      setNoteError(null);
      if (!trimmed) {
        setNoteError(msg("MSG-E001", "Lý do từ chối"));
        return;
      }
      if (trimmed.length > NOTE_MAX) {
        setNoteError(msg("MSG-E007", "Lý do từ chối", NOTE_MAX));
        return;
      }
    }

    if (!window.confirm(decision === "APPROVE" ? "Duyệt tài khoản này?" : "Từ chối tài khoản này?")) return;

    setError(null);
    setNotice(null);
    setNoteError(null);
    setBusy(true);
    try {
      const updated = await reviewAccount(id, decision, decision === "REJECT" ? trimmed : undefined);
      setLoaded({ id, detail: updated, loadError: null });
      setNotice(msg(decision === "APPROVE" ? "MSG-I006" : "MSG-I007"));
    } catch (e) {
      if (e instanceof ApiError && e.status === 400 && e.fields?.note) {
        setNoteError(e.fields.note);
      } else {
        setError(errorText(e));
        if (e instanceof ApiError && (e.status === 409 || e.code === "MSG-E021")) {
          try {
            const latest = await getAccount(id);
            setLoaded({ id, detail: latest, loadError: null });
          } catch {
            // Giữ nguyên thông báo lỗi nếu không tải lại được chi tiết.
          }
        }
      }
    } finally {
      setBusy(false);
    }
  }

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
        <h1 className="font-official text-2xl font-bold text-[#172030]">Duyệt tài khoản: {a.fullName}</h1>
      </div>

      {notice && <Notice>{notice}</Notice>}
      {error && <Alert>{error}</Alert>}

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

      {a.status === "PENDING" && (
        <section className="gov-sheet space-y-4 border-t-[3px] border-t-[#C9971A] p-5" data-testid="review-actions">
          <h2 className="text-base font-bold text-[#172030]">Quyết định phê duyệt tài khoản</h2>
          {!detail.basicInfoMatched && (
            <Alert>
              <span data-testid="basic-info-mismatch-warning">
                Không thể phê duyệt do thông tin cơ bản không khớp dữ liệu dân cư: {detail.basicInfoMismatches.join(", ")}.
                Vui lòng kiểm tra hoặc từ chối tài khoản.
              </span>
            </Alert>
          )}
          <label className="block text-sm">
            <span className="mb-1 block font-semibold text-[#172030]">Lý do từ chối</span>
            <textarea
              name="note"
              rows={3}
              value={note}
              disabled={busy}
              onChange={(e) => setNote(e.target.value)}
              aria-invalid={noteError ? true : undefined}
              className={`w-full rounded border bg-white px-3 py-2 text-[#172030] outline-none transition-colors focus:border-[#16325C] focus:ring-2 focus:ring-[#16325C]/20 disabled:bg-[#F1F5F9] disabled:text-[#475569] ${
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
              disabled={busy || !detail.basicInfoMatched}
              onClick={() => send("APPROVE")}
            >
              Duyệt
            </Button>
            <button
              type="button"
              data-testid="btn-reject"
              disabled={busy}
              onClick={() => send("REJECT")}
              className="rounded border border-[#B91C1C] bg-white px-4 py-2 text-sm font-semibold text-[#B91C1C] transition-colors hover:bg-[#FEF2F2] disabled:opacity-60"
            >
              Từ chối
            </button>
          </div>
        </section>
      )}
    </article>
  );
}
