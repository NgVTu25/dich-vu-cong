/*
 * SCR-OFF-002 – thông tin chung, tờ khai chỉ đọc, tệp, lịch sử, khối đối chiếu dữ liệu dân cư và khối tiếp nhận /
 * ra quyết định xử lý hồ sơ (DD-SCR-OFF-002 v0.4).
 */
"use client";

import Link from "next/link";
import { use, useCallback, useEffect, useMemo, useState } from "react";
import { useRequireAuth } from "@/components/AuthProvider";
import { DocumentList } from "@/components/DocumentList";
import { FormioFormLazy } from "@/components/FormioFormLazy";
import { RegistryVerification } from "@/components/RegistryVerification";
import { StatusBadge, STATUS_LABEL } from "@/components/StatusBadge";
import { Alert, Button, Notice } from "@/components/ui";
import { ApiError } from "@/lib/api";
import {
  decideApplication,
  downloadDocument,
  fetchDocumentBlob,
  getApplication,
  receiveApplication,
} from "@/lib/applications";
import { formatDate, formatDateTime } from "@/lib/format";
import { msg } from "@/lib/messages";
import type { ApplicationDecision, ApplicationDetail, DocumentInfo, VerificationResult } from "@/lib/types";

const ACTION_LABEL: Record<string, string> = {
  CREATE: "Tạo hồ sơ",
  SUBMIT: "Nộp hồ sơ",
  RECEIVE: "Tiếp nhận xử lý",
  APPROVE: "Phê duyệt",
  REJECT: "Từ chối",
  AUTO_REJECT: "Tự động từ chối",
  REQUEST_SUPPLEMENT: "Yêu cầu bổ sung",
};

const NOTE_MAX = 1000;

const DECISION_CONFIRM: Record<ApplicationDecision, string> = {
  APPROVE: "Phê duyệt hồ sơ này?",
  REQUEST_SUPPLEMENT: "Gửi yêu cầu bổ sung cho hồ sơ này?",
  REJECT: "Từ chối hồ sơ này?",
};

const DECISION_NOTICE: Record<ApplicationDecision, "MSG-I009" | "MSG-I010" | "MSG-I011"> = {
  APPROVE: "MSG-I009",
  REJECT: "MSG-I010",
  REQUEST_SUPPLEMENT: "MSG-I011",
};

function errorText(e: unknown) {
  return e instanceof ApiError ? e.message : msg("MSG-E999");
}

export function ApplicationDetailView({ params }: { params: Promise<{ id: string }> }) {
  const { id } = use(params);
  const { user } = useRequireAuth();
  const [app, setApp] = useState<ApplicationDetail | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [note, setNote] = useState("");
  const [noteError, setNoteError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const [basicInfoCheck, setBasicInfoCheck] = useState<{
    matched: boolean;
    mismatches: string[];
    nonBasicMismatches: string[];
  } | null>(null);

  const load = useCallback(() => getApplication(id).then(setApp), [id]);

  const handleVerificationResult = useCallback((result: VerificationResult) => {
    const nonBasicMismatches = (result.items ?? [])
      .filter((it) => it.result === "MISMATCH")
      .map((it) => it.label);
    setBasicInfoCheck({
      matched: result.basicInfoMatched ?? true,
      mismatches: result.basicInfoMismatches ?? [],
      nonBasicMismatches,
    });
  }, []);

  useEffect(() => {
    if (!user) return;
    load().catch((e) => setError(errorText(e)));
  }, [user, load]);

  const submission = useMemo(() => (app ? { data: app.formData } : undefined), [app]);

  const onDownload = (doc: DocumentInfo) => {
    setError(null);
    downloadDocument(id, doc).catch((e) => setError(errorText(e)));
  };

  const onFetchPreview = useCallback((doc: DocumentInfo) => fetchDocumentBlob(id, doc.id), [id]);

  async function onReceive() {
    setError(null);
    setNotice(null);
    setNoteError(null);
    if (!window.confirm("Tiếp nhận xử lý hồ sơ này?")) return;
    setBusy(true);
    try {
      const updated = await receiveApplication(id);
      setApp(updated);
      setNotice(msg("MSG-I008"));
    } catch (e) {
      setError(errorText(e));
      if (e instanceof ApiError && e.status === 409) await load().catch(() => undefined);
    } finally {
      setBusy(false);
    }
  }

  async function onDecide(decision: ApplicationDecision) {
    setError(null);
    setNotice(null);
    setNoteError(null);
    const trimmed = note.trim();
    if (decision === "REJECT" && !trimmed) {
      setNoteError(msg("MSG-E001", "Lý do từ chối"));
      return;
    }
    if (decision === "REQUEST_SUPPLEMENT" && !trimmed) {
      setNoteError(msg("MSG-E001", "Nội dung yêu cầu bổ sung"));
      return;
    }
    if (trimmed.length > NOTE_MAX) {
      setNoteError(msg("MSG-E007", "Ghi chú / lý do", NOTE_MAX));
      return;
    }
    if (!window.confirm(DECISION_CONFIRM[decision])) return;
    setBusy(true);
    try {
      const updated = await decideApplication(id, decision, trimmed || undefined);
      setApp(updated);
      setNote("");
      setNotice(msg(DECISION_NOTICE[decision]));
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
    <Link href="/ho-so" className="inline-block text-sm font-medium text-[#16325C] hover:underline">
      ← Danh sách hồ sơ
    </Link>
  );

  if (!user) return <p className="text-sm text-[#475569]">Đang tải...</p>;
  if (!app) {
    return error ? (
      <div className="space-y-3">
        {back}
        <Alert>{error}</Alert>
      </div>
    ) : (
      <p className="text-sm text-[#475569]">Đang tải...</p>
    );
  }

  return (
    <article className="space-y-5">
      {back}

      <div className="gov-sheet border-t-[3px] border-t-[#16325C] p-5">
        <h1 className="font-official text-2xl font-bold text-[#172030]">{app.procedureName}</h1>
        <dl
          className="mt-4 grid gap-x-6 gap-y-2 border-t border-[#D8E0EA] pt-4 text-sm md:grid-cols-[180px_1fr]"
          data-testid="application-info"
        >
          <dt className="font-semibold text-[#475569]">Mã hồ sơ</dt>
          <dd className="font-mono tabular-nums font-semibold" data-testid="application-code">{app.code}</dd>
          <dt className="font-semibold text-[#475569]">Người nộp</dt>
          <dd className="tabular-nums" data-testid="applicant">
            {app.applicantName} – CCCD {app.applicantCitizenId}
          </dd>
          <dt className="font-semibold text-[#475569]">Trạng thái</dt>
          <dd>
            <StatusBadge status={app.status} />
          </dd>
          <dt className="font-semibold text-[#475569]">Ngày nộp</dt>
          <dd className="tabular-nums">{formatDateTime(app.submittedAt)}</dd>
          <dt className="font-semibold text-[#475569]">Hạn giải quyết</dt>
          <dd className="tabular-nums font-semibold">{formatDate(app.dueDate)}</dd>
          {app.assigneeName && (
            <>
              <dt className="font-semibold text-[#475569]">Cán bộ phụ trách</dt>
              <dd data-testid="assignee-name">{app.assigneeName}</dd>
            </>
          )}
          {app.officerNote && (
            <>
              <dt className="font-semibold text-[#475569]">Ghi chú cán bộ</dt>
              <dd data-testid="officer-note" className="whitespace-pre-wrap text-[#172030]">
                {app.officerNote}
              </dd>
            </>
          )}
        </dl>
      </div>
      {notice && <Notice>{notice}</Notice>}
      {error && <Alert>{error}</Alert>}

      <RegistryVerification applicationId={app.id} onResult={handleVerificationResult} />

      {app.status === "SUBMITTED" && (
        <section
          className="gov-sheet space-y-3 border-t-[3px] border-t-[#D4A017] p-5"
          data-testid="application-actions"
        >
          <h2 className="text-base font-bold text-[#172030]">Tiếp nhận xử lý hồ sơ</h2>
          <p className="text-sm text-[#475569]">
            Tiếp nhận hồ sơ để chuyển sang trạng thái Đang xử lý trước khi thẩm định và ra quyết định.
          </p>
          <div>
            <Button type="button" data-testid="btn-receive" disabled={busy} onClick={onReceive}>
              Tiếp nhận xử lý
            </Button>
          </div>
        </section>
      )}

      {app.status === "IN_REVIEW" && (
        <section
          className="gov-sheet space-y-4 border-t-[3px] border-t-[#D4A017] p-5"
          data-testid="application-actions"
        >
          <h2 className="text-base font-bold text-[#172030]">Quyết định xử lý hồ sơ</h2>
          {basicInfoCheck && !basicInfoCheck.matched && (
            <Alert>
              <span data-testid="basic-info-mismatch-warning">
                {msg("MSG-E021", basicInfoCheck.mismatches.join(", "))} Có thể yêu cầu bổ sung hoặc từ chối hồ sơ.
              </span>
            </Alert>
          )}
          {basicInfoCheck && basicInfoCheck.matched && basicInfoCheck.nonBasicMismatches.length > 0 && (
            <div
              role="status"
              data-testid="non-basic-mismatch-notice"
              className="rounded border border-[#F59E0B] bg-[#FFFBEB] px-4 py-3 text-sm text-[#92400E]"
            >
              Lưu ý: Có {basicInfoCheck.nonBasicMismatches.length} mục không bắt buộc khai báo lệch so với dữ liệu dân cư (
              {basicInfoCheck.nonBasicMismatches.join(", ")}). Thông tin cơ bản đã khớp nên vẫn có thể phê duyệt hồ sơ.
            </div>
          )}
          <label className="block text-sm">
            <span className="mb-1 block font-semibold text-[#1E293B]">
              Ghi chú / lý do xử lý{" "}
              <span className="font-normal text-[#64748B]">
                (bắt buộc khi từ chối hoặc yêu cầu bổ sung, tối đa {NOTE_MAX} ký tự)
              </span>
            </span>
            <textarea
              name="note"
              rows={3}
              value={note}
              onChange={(e) => setNote(e.target.value)}
              aria-invalid={noteError ? true : undefined}
              className={`w-full rounded border bg-white px-3 py-2 outline-none focus:border-[#16325C] ${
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
            <button
              type="button"
              data-testid="btn-approve"
              disabled={busy || (basicInfoCheck !== null && !basicInfoCheck.matched)}
              onClick={() => onDecide("APPROVE")}
              className="rounded border border-[#14532D] bg-[#166534] px-4 py-2 text-sm font-semibold text-white transition-colors hover:bg-[#14532D] disabled:cursor-not-allowed disabled:opacity-50"
            >
              Phê duyệt
            </button>
            <button
              type="button"
              data-testid="btn-supplement"
              disabled={busy}
              onClick={() => onDecide("REQUEST_SUPPLEMENT")}
              className="rounded border border-[#B45309] bg-white px-4 py-2 text-sm font-semibold text-[#B45309] transition-colors hover:bg-[#FFFBEB] disabled:opacity-60"
            >
              Yêu cầu bổ sung
            </button>
            <button
              type="button"
              data-testid="btn-reject"
              disabled={busy}
              onClick={() => onDecide("REJECT")}
              className="rounded border border-[#A61C1C] bg-white px-4 py-2 text-sm font-semibold text-[#A61C1C] transition-colors hover:bg-[#FEF2F2] disabled:opacity-60"
            >
              Từ chối
            </button>
          </div>
        </section>
      )}

      <section className="gov-sheet p-5">
        <h2 className="mb-3 border-l-3 border-l-[#16325C] pl-2.5 text-base font-bold text-[#16325C]">Tờ khai</h2>
        <FormioFormLazy schema={app.formSchema} submission={submission} readOnly />
      </section>

      <section className="space-y-2.5">
        <h2 className="border-l-3 border-l-[#16325C] pl-2.5 text-base font-bold text-[#16325C]">Thành phần hồ sơ</h2>
        <DocumentList
          requiredDocuments={app.requiredDocuments}
          documents={app.documents}
          fetchPreview={onFetchPreview}
          onDownload={onDownload}
        />
      </section>

      <section className="space-y-2.5">
        <h2 className="border-l-3 border-l-[#16325C] pl-2.5 text-base font-bold text-[#16325C]">Lịch sử xử lý</h2>
        <div className="gov-sheet overflow-x-auto">
          <table className="w-full text-sm" data-testid="application-history">
            <thead className="border-b border-[#D8E0EA] bg-[#EDF1F7] text-left text-xs font-bold uppercase tracking-wide text-[#334155]">
              <tr>
                <th className="px-4 py-2.5">Thời gian</th>
                <th className="px-4 py-2.5">Thao tác</th>
                <th className="px-4 py-2.5">Người thực hiện</th>
                <th className="px-4 py-2.5">Trạng thái</th>
                <th className="px-4 py-2.5">Ghi chú</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-[#E2E8F0]">
              {app.events.map((e, i) => (
                <tr key={i}>
                  <td className="px-4 py-2.5 tabular-nums">{formatDateTime(e.createdAt)}</td>
                  <td className="px-4 py-2.5 font-medium">{ACTION_LABEL[e.action] ?? e.action}</td>
                  <td className="px-4 py-2.5">{e.actorName}</td>
                  <td className="px-4 py-2.5">
                    {e.fromStatus ? `${STATUS_LABEL[e.fromStatus]} → ` : ""}
                    {STATUS_LABEL[e.toStatus]}
                  </td>
                  <td className="px-4 py-2.5 text-[#475569]">{e.comment}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </section>
    </article>
  );
}
