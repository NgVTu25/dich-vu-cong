/* SCR-CIT-005 – thông tin chung, tờ khai chỉ đọc, giấy tờ (tải về được), lịch sử (DD-SCR-CIT-005). */
"use client";

import Link from "next/link";
import { use, useCallback, useEffect, useMemo, useState } from "react";
import { ApiError } from "@/lib/api";
import { downloadDocument, fetchDocumentBlob, getApplication } from "@/lib/applications";
import { formatDate, formatDateTime } from "@/lib/format";
import { msg } from "@/lib/messages";
import type { ApplicationDetail, DocumentInfo } from "@/lib/types";
import { useAuth } from "@/components/AuthProvider";
import { Alert } from "@/components/ui";
import { DocumentList } from "@/components/DocumentList";
import { FormioFormLazy } from "@/components/FormioFormLazy";
import { StatusBadge, STATUS_LABEL } from "@/components/StatusBadge";

const ACTION_LABEL: Record<string, string> = {
  CREATE: "Tạo hồ sơ",
  SUBMIT: "Nộp hồ sơ",
  RECEIVE: "Tiếp nhận xử lý",
  APPROVE: "Phê duyệt",
  REJECT: "Từ chối",
  AUTO_REJECT: "Tự động từ chối",
  REQUEST_SUPPLEMENT: "Yêu cầu bổ sung",
};

function errorText(e: unknown) {
  return e instanceof ApiError ? e.message : msg("MSG-E999");
}

export function ApplicationDetailView({ params }: { params: Promise<{ id: string }> }) {
  const { id } = use(params);
  const { user, loading } = useAuth();
  const [app, setApp] = useState<ApplicationDetail | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (!user) return;
    getApplication(id).then(setApp).catch((e) => setError(errorText(e)));
  }, [id, user]);

  const submission = useMemo(() => (app ? { data: app.formData } : undefined), [app]);

  const onDownload = (doc: DocumentInfo) => {
    setError(null);
    downloadDocument(id, doc).catch((e) => setError(errorText(e)));
  };

  const onFetchPreview = useCallback((doc: DocumentInfo) => fetchDocumentBlob(id, doc.id), [id]);

  if (loading) return <p className="text-sm text-[#57534E]">Đang tải...</p>;
  if (!user) {
    return (
      <div className="gov-sheet p-5 text-sm">
        Vui lòng{" "}
        <Link href="/dang-nhap" className="font-semibold text-[#A61C1C] underline">
          đăng nhập
        </Link>{" "}
        để xem hồ sơ.
      </div>
    );
  }
  if (!app) return error ? <Alert>{error}</Alert> : <p className="text-sm text-[#57534E]">Đang tải...</p>;

  return (
    <article className="space-y-5">
      <Link href="/ho-so" className="inline-block text-sm font-medium text-[#8B1515] hover:underline">
        ← Hồ sơ của tôi
      </Link>

      <div className="gov-sheet border-t-[3px] border-t-[#A61C1C] p-5">
        <h1 className="font-official text-2xl font-bold text-[#1C1917]">{app.procedureName}</h1>
        <dl
          className="mt-4 grid gap-x-6 gap-y-2 border-t border-[#E2DCD0] pt-4 text-sm md:grid-cols-[180px_1fr]"
          data-testid="application-info"
        >
          <dt className="font-semibold text-[#57534E]">Mã hồ sơ</dt>
          <dd className="font-mono tabular-nums font-semibold" data-testid="application-code">
            {app.code ?? "(chưa có)"}
          </dd>
          <dt className="font-semibold text-[#57534E]">Trạng thái</dt>
          <dd>
            <StatusBadge status={app.status} />
          </dd>
          <dt className="font-semibold text-[#57534E]">Ngày nộp</dt>
          <dd className="tabular-nums">{formatDateTime(app.submittedAt)}</dd>
          <dt className="font-semibold text-[#57534E]">Hạn giải quyết</dt>
          <dd className="tabular-nums font-semibold">{formatDate(app.dueDate)}</dd>
          {app.officerNote && (
            <>
              <dt className="font-semibold text-[#57534E]">Ghi chú cán bộ</dt>
              <dd data-testid="officer-note" className="whitespace-pre-wrap text-[#1C1917]">
                {app.officerNote}
              </dd>
            </>
          )}
        </dl>
        {app.status === "DRAFT" && (
          <Link
            href={`/thu-tuc/${app.procedureCode}/nop-ho-so`}
            className="mt-4 inline-block rounded border border-[#8B1515] bg-[#A61C1C] px-4 py-1.5 text-sm font-semibold text-white hover:bg-[#851414]"
          >
            Tiếp tục kê khai
          </Link>
        )}
        {app.status === "NEED_SUPPLEMENT" && (
          <div className="mt-4 space-y-3 border-t border-[#E2DCD0] pt-4">
            {app.officerNote && (
              <div
                role="status"
                data-testid="supplement-note-banner"
                className="rounded border border-[#F59E0B] bg-[#FFFBEB] px-4 py-3 text-sm text-[#92400E]"
              >
                <span className="font-semibold">Yêu cầu cần sửa của cán bộ: </span>
                <span className="whitespace-pre-wrap">{app.officerNote}</span>
              </div>
            )}
            <Link
              href={`/thu-tuc/${app.procedureCode}/nop-ho-so?applicationId=${app.id}`}
              data-testid="btn-edit-resubmit"
              className="inline-block rounded border border-[#B45309] bg-[#D97706] px-4 py-2 text-sm font-semibold text-white hover:bg-[#B45309]"
            >
              Sửa và nộp lại hồ sơ
            </Link>
          </div>
        )}
      </div>
      {error && <Alert>{error}</Alert>}

      <section className="gov-sheet p-5">
        <h2 className="mb-3 border-l-3 border-l-[#A61C1C] pl-2.5 text-base font-bold text-[#7A1111]">Tờ khai</h2>
        <FormioFormLazy schema={app.formSchema} submission={submission} readOnly />
      </section>

      <section className="space-y-2.5">
        <h2 className="border-l-3 border-l-[#A61C1C] pl-2.5 text-base font-bold text-[#7A1111]">Thành phần hồ sơ</h2>
        <DocumentList
          requiredDocuments={app.requiredDocuments}
          documents={app.documents}
          fetchPreview={onFetchPreview}
          onDownload={onDownload}
        />
      </section>

      <section className="space-y-2.5">
        <h2 className="border-l-3 border-l-[#A61C1C] pl-2.5 text-base font-bold text-[#7A1111]">Lịch sử xử lý</h2>
        <div className="gov-sheet overflow-x-auto">
          <table className="w-full text-sm" data-testid="application-history">
            <thead className="border-b border-[#E2DCD0] bg-[#F5EFE6] text-left text-xs font-bold uppercase tracking-wide text-[#44403C]">
              <tr>
                <th className="px-4 py-2.5">Thời gian</th>
                <th className="px-4 py-2.5">Thao tác</th>
                <th className="px-4 py-2.5">Người thực hiện</th>
                <th className="px-4 py-2.5">Trạng thái</th>
                <th className="px-4 py-2.5">Ghi chú</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-[#EFECE6]">
              {app.events.map((e, i) => (
                <tr key={i}>
                  <td className="px-4 py-2.5 tabular-nums">{formatDateTime(e.createdAt)}</td>
                  <td className="px-4 py-2.5 font-medium">{ACTION_LABEL[e.action] ?? e.action}</td>
                  <td className="px-4 py-2.5">{e.actorName}</td>
                  <td className="px-4 py-2.5">
                    {e.fromStatus ? `${STATUS_LABEL[e.fromStatus]} → ` : ""}
                    {STATUS_LABEL[e.toStatus]}
                  </td>
                  <td className="px-4 py-2.5 text-[#44403C]">{e.comment}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </section>
    </article>
  );
}
