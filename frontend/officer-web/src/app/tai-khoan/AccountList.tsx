/* SCR-OFF-004 – danh sách tài khoản người dân theo trạng thái, mặc định chờ duyệt (DD-SCR-OFF-004). */
"use client";

import Link from "next/link";
import { useEffect, useState } from "react";
import { ACCOUNT_STATUS_LABEL } from "@/components/AccountStatus";
import { useRequireAuth } from "@/components/AuthProvider";
import { Pager } from "@/components/Pager";
import { Alert, Notice } from "@/components/ui";
import { autoRejectMismatchedAccounts, listAccounts } from "@/lib/accounts";
import { ApiError } from "@/lib/api";
import { formatDateTime } from "@/lib/format";
import { msg } from "@/lib/messages";
import type { AccountRow, AccountStatus, PageResult } from "@/lib/types";

const FILTERS: AccountStatus[] = ["PENDING", "ACTIVE", "REJECTED"];

export function AccountList() {
  const { user } = useRequireAuth();
  const [status, setStatus] = useState<AccountStatus>("PENDING");
  const [page, setPage] = useState(0);
  const [reloadTick, setReloadTick] = useState(0);
  const [data, setData] = useState<PageResult<AccountRow> | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [filtering, setFiltering] = useState(false);

  useEffect(() => {
    if (!user) return;
    let cancelled = false;
    listAccounts({ status, page })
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

  async function onAutoReject() {
    setError(null);
    setNotice(null);
    if (
      !window.confirm(
        "Hệ thống sẽ kiểm tra tất cả tài khoản đang Chờ duyệt và tự động từ chối các tài khoản có CCCD, Họ tên hoặc Số điện thoại không khớp dữ liệu dân cư. Tiếp tục?"
      )
    ) {
      return;
    }
    setFiltering(true);
    try {
      const r = await autoRejectMismatchedAccounts();
      const base = msg("MSG-I013", r.checkedCount, r.rejectedCount);
      setNotice(r.rejectedCitizenIds.length > 0 ? `${base} CCCD: ${r.rejectedCitizenIds.join(", ")}.` : base);
      setReloadTick((t) => t + 1);
    } catch (e) {
      setError(e instanceof ApiError ? e.message : msg("MSG-E999"));
    } finally {
      setFiltering(false);
    }
  }

  if (!user) return <p className="text-sm text-[#475569]">Đang tải...</p>;

  return (
    <section className="space-y-4">
      <div className="gov-sheet flex flex-wrap items-end justify-between gap-3 border-t-[3px] border-t-[#16325C] px-5 py-4">
        <div>
          <h1 className="font-official text-2xl font-bold text-[#172030]">Duyệt tài khoản người dân</h1>
          {data && (
            <p className="mt-0.5 text-xs text-[#475569]">
              Tổng số: <span className="tabular-nums font-semibold text-[#172030]">{data.totalItems}</span> tài khoản
            </p>
          )}
        </div>
        <div className="flex flex-wrap items-end gap-3">
          <button
            type="button"
            data-testid="btn-auto-reject-accounts"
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
                setStatus(e.target.value as AccountStatus);
                setPage(0);
                setNotice(null);
              }}
            >
              {FILTERS.map((s) => (
                <option key={s} value={s}>
                  {ACCOUNT_STATUS_LABEL[s]}
                </option>
              ))}
            </select>
          </label>
        </div>
      </div>
      {notice && <Notice>{notice}</Notice>}
      {error && <Alert>{error}</Alert>}
      {data && data.items.length === 0 && (
        <p className="gov-sheet p-5 text-sm text-[#475569]">Không có tài khoản.</p>
      )}
      {data && data.items.length > 0 && (
        <div className="gov-sheet overflow-x-auto">
          <table className="w-full text-sm" data-testid="account-table">
            <thead className="border-b border-[#D8E0EA] bg-[#EDF1F7] text-left text-xs font-bold uppercase tracking-wide text-[#334155]">
              <tr>
                <th className="px-4 py-2.5">Họ tên</th>
                <th className="px-4 py-2.5">Số CCCD</th>
                <th className="px-4 py-2.5">Điện thoại</th>
                <th className="px-4 py-2.5">Email</th>
                <th className="px-4 py-2.5">Ngày đăng ký</th>
                <th className="px-4 py-2.5">Dữ liệu dân cư</th>
                <th className="px-4 py-2.5">Trạng thái</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-[#E2E8F0]">
              {data.items.map((a) => (
                <tr key={a.id} data-testid="account-row" className="hover:bg-[#F8FAFC]">
                  <td className="px-4 py-2.5 font-medium">
                    <Link href={`/tai-khoan/${a.id}`} className="font-semibold text-[#16325C] hover:underline">
                      {a.fullName}
                    </Link>
                  </td>
                  <td className="px-4 py-2.5 font-mono tabular-nums">{a.citizenId}</td>
                  <td className="px-4 py-2.5 tabular-nums">{a.phone}</td>
                  <td className="px-4 py-2.5">{a.email}</td>
                  <td className="px-4 py-2.5 tabular-nums">{formatDateTime(a.createdAt)}</td>
                  <td
                    className={`px-4 py-2.5 font-medium ${a.inRegistry ? "text-[#166534]" : "bg-[#FEFCE8] text-[#92400E]"}`}
                    data-testid="in-registry"
                  >
                    {a.inRegistry ? "Có" : "Không có"}
                  </td>
                  <td className="px-4 py-2.5 font-medium">{ACCOUNT_STATUS_LABEL[a.status]}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      {data && <Pager page={page} totalPages={data.totalPages} onChange={setPage} />}
    </section>
  );
}
