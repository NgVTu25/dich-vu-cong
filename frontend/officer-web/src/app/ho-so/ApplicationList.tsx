/* SCR-OFF-001 – danh sách hồ sơ, lọc theo trạng thái (gồm Tất cả), cột Tiếp nhận / Thao tác (DD-SCR-OFF-001 v0.3). */
"use client";

import Link from "next/link";
import { useEffect, useState } from "react";
import { useRequireAuth } from "@/components/AuthProvider";
import { Pager } from "@/components/Pager";
import { StatusBadge, STATUS_LABEL } from "@/components/StatusBadge";
import { Alert, Notice } from "@/components/ui";
import { ApiError } from "@/lib/api";
import { autoRejectMismatchedApplications, listApplications, receiveApplication } from "@/lib/applications";
import { formatDate, formatDateTime } from "@/lib/format";
import { msg } from "@/lib/messages";
import type { ApplicationRow, ApplicationStatus, PageResult } from "@/lib/types";

type StatusFilter = ApplicationStatus | "ALL";

const FILTERS: StatusFilter[] = ["ALL", "SUBMITTED", "IN_REVIEW", "NEED_SUPPLEMENT", "APPROVED", "REJECTED"];
const FILTER_LABEL: Record<StatusFilter, string> = {
  ALL: "Tất cả",
  ...STATUS_LABEL,
};
const OPEN: ApplicationStatus[] = ["SUBMITTED", "IN_REVIEW", "NEED_SUPPLEMENT"];

function todayVn(): string {
  return new Intl.DateTimeFormat("en-CA", { timeZone: "Asia/Ho_Chi_Minh" }).format(new Date());
}

export function ApplicationList() {
  const { user } = useRequireAuth();
  const [status, setStatus] = useState<StatusFilter>("SUBMITTED");
  const [page, setPage] = useState(0);
  const [reloadTick, setReloadTick] = useState(0);
  const [data, setData] = useState<PageResult<ApplicationRow> | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [receivingId, setReceivingId] = useState<string | null>(null);
  const [filtering, setFiltering] = useState(false);

  useEffect(() => {
    if (!user) return;
    let cancelled = false;
    listApplications({ status, page })
      .then((r) => {
        if (!cancelled) {
          setData(r);
          setError(null);
        }
      })
      .catch((e) => {
        if (!cancelled) setError(e instanceof ApiError ? e.message : msg("MSG-E999"));
      });
    return () => {
      cancelled = true;
    };
  }, [user, status, page, reloadTick]);

  async function onReceiveRow(a: ApplicationRow) {
    setError(null);
    setNotice(null);
    if (!window.confirm(`Tiếp nhận xử lý hồ sơ ${a.code}?`)) return;
    setReceivingId(a.id);
    try {
      await receiveApplication(a.id);
      setNotice(msg("MSG-I008"));
      setReloadTick((t) => t + 1);
    } catch (e) {
      setError(e instanceof ApiError ? e.message : msg("MSG-E999"));
      if (e instanceof ApiError && e.status === 409) setReloadTick((t) => t + 1);
    } finally {
      setReceivingId(null);
    }
  }

  async function onAutoReject() {
    setError(null);
    setNotice(null);
    if (
      !window.confirm(
        "Hệ thống sẽ kiểm tra tất cả hồ sơ Đã nộp / Đang xử lý và tự động từ chối các hồ sơ có thông tin cơ bản (CCCD, Họ tên, SĐT) không khớp dữ liệu dân cư. Tiếp tục?"
      )
    ) {
      return;
    }
    setFiltering(true);
    try {
      const r = await autoRejectMismatchedApplications();
      const base = msg("MSG-I012", r.checkedCount, r.rejectedCount);
      setNotice(r.rejectedCodes.length > 0 ? `${base} Mã hồ sơ: ${r.rejectedCodes.join(", ")}.` : base);
      setReloadTick((t) => t + 1);
    } catch (e) {
      setError(e instanceof ApiError ? e.message : msg("MSG-E999"));
    } finally {
      setFiltering(false);
    }
  }

  if (!user) return <p className="text-sm text-[#475569]">Đang tải...</p>;
  const today = todayVn();

  return (
    <section className="space-y-4">
      <div className="gov-sheet flex flex-wrap items-end justify-between gap-3 border-t-[3px] border-t-[#16325C] px-5 py-4">
        <div>
          <h1 className="font-official text-2xl font-bold text-[#172030]">Hồ sơ</h1>
          {data && (
            <p className="mt-0.5 text-xs text-[#475569]">
              Tổng số: <span className="tabular-nums font-semibold text-[#172030]">{data.totalItems}</span> hồ sơ
            </p>
          )}
        </div>
        <div className="flex flex-wrap items-end gap-3">
          <button
            type="button"
            data-testid="btn-auto-reject-applications"
            disabled={filtering}
            onClick={onAutoReject}
            className="rounded border border-[#A61C1C] bg-white px-3.5 py-1.5 text-sm font-semibold text-[#A61C1C] transition-colors hover:bg-[#FEF2F2] disabled:opacity-60"
          >
            {filtering ? "Đang lọc..." : "Lọc & tự động từ chối đơn không khớp"}
          </button>
          <label className="text-sm">
            <span className="mr-2 font-medium text-[#334155]">Trạng thái</span>
            <select
              data-testid="status-filter"
              className="rounded border border-[#CBD5E1] bg-white px-2.5 py-1.5 text-sm text-[#172030] outline-none focus:border-[#16325C]"
              value={status}
              onChange={(e) => {
                setStatus(e.target.value as StatusFilter);
                setPage(0);
                setNotice(null);
              }}
            >
              {FILTERS.map((s) => (
                <option key={s} value={s}>
                  {FILTER_LABEL[s]}
                </option>
              ))}
            </select>
          </label>
        </div>
      </div>
      {notice && <Notice>{notice}</Notice>}
      {error && <Alert>{error}</Alert>}
      {data && data.items.length === 0 && (
        <p className="gov-sheet p-5 text-sm text-[#475569]">Không có hồ sơ.</p>
      )}
      {data && data.items.length > 0 && (
        <div className="gov-sheet overflow-x-auto">
          <table className="w-full text-sm" data-testid="application-table">
            <thead className="border-b border-[#D8E0EA] bg-[#EDF1F7] text-left text-xs font-bold uppercase tracking-wide text-[#334155]">
              <tr>
                <th className="px-4 py-2.5">Mã hồ sơ</th>
                <th className="px-4 py-2.5">Thủ tục</th>
                <th className="px-4 py-2.5">Người nộp</th>
                <th className="px-4 py-2.5">Ngày nộp</th>
                <th className="px-4 py-2.5">Hạn giải quyết</th>
                <th className="px-4 py-2.5">Trạng thái</th>
                <th className="px-4 py-2.5">Tiếp nhận / Thao tác</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-[#E2E8F0]">
              {data.items.map((a) => {
                const overdue = !!a.dueDate && a.dueDate < today && OPEN.includes(a.status);
                const waitingReceive = a.status === "SUBMITTED";
                return (
                  <tr key={a.id} data-testid="application-row" className="hover:bg-[#F8FAFC]">
                    <td className="px-4 py-2.5 font-mono tabular-nums">
                      <Link href={`/ho-so/${a.id}`} className="font-semibold text-[#16325C] hover:underline">
                        {a.code}
                      </Link>
                    </td>
                    <td className="px-4 py-2.5 font-medium text-[#172030]">{a.procedureName}</td>
                    <td className="px-4 py-2.5">
                      <div className="font-medium text-[#172030]">{a.applicantName}</div>
                      <div className="tabular-nums text-xs text-[#64748B]">{a.applicantCitizenId}</div>
                    </td>
                    <td className="px-4 py-2.5 tabular-nums text-[#334155]">{formatDateTime(a.submittedAt).slice(-10)}</td>
                    <td
                      className={`px-4 py-2.5 tabular-nums ${overdue ? "font-semibold text-[#B91C1C]" : "text-[#334155]"}`}
                      data-overdue={overdue}
                    >
                      {formatDate(a.dueDate)}
                    </td>
                    <td className="px-4 py-2.5">
                      <StatusBadge status={a.status} />
                    </td>
                    <td className="px-4 py-2.5" data-testid="receive-cell">
                      {waitingReceive ? (
                        <div className="flex flex-wrap items-center gap-2">
                          <span className="text-xs font-medium text-[#92400E]">Chưa tiếp nhận</span>
                          <button
                            type="button"
                            data-testid="btn-receive-row"
                            disabled={receivingId === a.id}
                            onClick={() => onReceiveRow(a)}
                            className="rounded border border-[#0F2342] bg-[#16325C] px-2.5 py-1 text-xs font-semibold text-white transition-colors hover:bg-[#0F2342] disabled:opacity-60"
                          >
                            Tiếp nhận
                          </button>
                          <Link href={`/ho-so/${a.id}`} className="text-xs font-medium text-[#16325C] hover:underline">
                            Xem
                          </Link>
                        </div>
                      ) : (
                        <div className="space-y-0.5 text-xs">
                          <div className="flex flex-wrap items-center gap-2">
                            <span className="font-semibold text-[#166534]">Đã tiếp nhận</span>
                            <Link href={`/ho-so/${a.id}`} className="font-medium text-[#16325C] hover:underline">
                              {a.status === "IN_REVIEW" ? "Xử lý" : "Xem"}
                            </Link>
                          </div>
                          {a.assigneeName && <div className="text-[#475569]">{a.assigneeName}</div>}
                        </div>
                      )}
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
      )}
      {data && <Pager page={page} totalPages={data.totalPages} onChange={setPage} />}
    </section>
  );
}
