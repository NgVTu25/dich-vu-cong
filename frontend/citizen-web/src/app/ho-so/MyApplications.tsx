/* SCR-CIT-004 – danh sách hồ sơ của người dân, mới nhất trước, 20 dòng/trang (DD-SCR-CIT-004). */
"use client";

import Link from "next/link";
import { useEffect, useState } from "react";
import { ApiError } from "@/lib/api";
import { listMyApplications } from "@/lib/applications";
import { formatDate, formatDateTime } from "@/lib/format";
import { msg } from "@/lib/messages";
import type { ApplicationSummary, PageResult } from "@/lib/types";
import { useAuth } from "@/components/AuthProvider";
import { Alert } from "@/components/ui";
import { StatusBadge } from "@/components/StatusBadge";

export function MyApplications() {
  const { user, loading } = useAuth();
  const [page, setPage] = useState(0);
  const [result, setResult] = useState<PageResult<ApplicationSummary> | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (!user) return;
    listMyApplications({ page, size: 20 })
      .then(setResult)
      .catch((e) => setError(e instanceof ApiError ? e.message : msg("MSG-E999")));
  }, [user, page]);

  if (loading) return <p className="text-sm text-[#57534E]">Đang tải...</p>;
  if (!user) {
    return (
      <div className="gov-sheet p-5 text-sm">
        Vui lòng{" "}
        <Link href="/dang-nhap" className="font-semibold text-[#A61C1C] underline">
          đăng nhập
        </Link>{" "}
        để xem hồ sơ của bạn.
      </div>
    );
  }

  return (
    <section className="space-y-4">
      <div className="gov-sheet flex flex-wrap items-center justify-between gap-3 border-t-[3px] border-t-[#A61C1C] px-5 py-4">
        <div>
          <h1 className="font-official text-2xl font-bold text-[#1C1917]">Hồ sơ của tôi</h1>
          {result && (
            <p className="mt-0.5 text-xs text-[#57534E]">
              Tổng số: <span className="tabular-nums font-semibold text-[#1C1917]">{result.totalItems}</span> hồ sơ
            </p>
          )}
        </div>
        <Link
          href="/"
          className="rounded border border-[#A61C1C] bg-[#FAF5EF] px-3.5 py-1.5 text-sm font-semibold text-[#8B1515] hover:bg-[#A61C1C] hover:text-white"
        >
          + Nộp hồ sơ mới
        </Link>
      </div>

      {error && <Alert>{error}</Alert>}
      {!result ? (
        !error && <p className="text-sm text-[#57534E]">Đang tải...</p>
      ) : result.items.length === 0 ? (
        <p className="gov-sheet p-5 text-sm text-[#57534E]">
          Bạn chưa có hồ sơ nào.{" "}
          <Link href="/" className="font-semibold text-[#A61C1C] underline">
            Chọn thủ tục
          </Link>{" "}
          để nộp hồ sơ.
        </p>
      ) : (
        <>
          <div className="gov-sheet overflow-x-auto">
            <table className="w-full text-sm" data-testid="application-list">
              <thead className="border-b border-[#E2DCD0] bg-[#F5EFE6] text-left text-xs font-bold uppercase tracking-wide text-[#44403C]">
                <tr>
                  <th className="px-4 py-2.5">Mã hồ sơ</th>
                  <th className="px-4 py-2.5">Thủ tục</th>
                  <th className="px-4 py-2.5">Ngày nộp</th>
                  <th className="px-4 py-2.5">Hạn giải quyết</th>
                  <th className="px-4 py-2.5">Trạng thái</th>
                  <th className="px-4 py-2.5"></th>
                </tr>
              </thead>
              <tbody className="divide-y divide-[#EFECE6]">
                {result.items.map((a) => (
                  <tr key={a.id} data-testid="application-row" className="hover:bg-[#FAF7F2]">
                    <td className="px-4 py-2.5 font-mono tabular-nums">
                      <Link href={`/ho-so/${a.id}`} className="font-semibold text-[#8B1515] hover:underline">
                        {a.code ?? "(chưa có)"}
                      </Link>
                    </td>
                    <td className="px-4 py-2.5 font-medium text-[#1C1917]">{a.procedureName}</td>
                    <td className="px-4 py-2.5 tabular-nums text-[#44403C]">{formatDateTime(a.submittedAt)}</td>
                    <td className="px-4 py-2.5 tabular-nums text-[#44403C]">{formatDate(a.dueDate)}</td>
                    <td className="px-4 py-2.5">
                      <StatusBadge status={a.status} />
                    </td>
                    <td className="px-4 py-2.5 text-right whitespace-nowrap">
                      {a.status === "DRAFT" ? (
                        <Link
                          href={`/thu-tuc/${a.procedureCode}/nop-ho-so`}
                          className="font-semibold text-[#8B1515] hover:underline"
                        >
                          Tiếp tục kê khai
                        </Link>
                      ) : a.status === "NEED_SUPPLEMENT" ? (
                        <Link
                          href={`/thu-tuc/${a.procedureCode}/nop-ho-so?applicationId=${a.id}`}
                          className="font-semibold text-[#9A3412] hover:underline"
                        >
                          Sửa &amp; nộp lại
                        </Link>
                      ) : (
                        <Link href={`/ho-so/${a.id}`} className="font-semibold text-[#8B1515] hover:underline">
                          Xem
                        </Link>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          {result.totalPages > 1 && (
            <div className="flex items-center gap-3 text-sm text-[#44403C]">
              <button
                disabled={page === 0}
                onClick={() => setPage((p) => p - 1)}
                className="rounded border border-[#D6CFC2] bg-white px-3 py-1 hover:bg-[#FAF7F2] disabled:opacity-50"
              >
                Trước
              </button>
              <span className="tabular-nums">
                Trang {page + 1}/{result.totalPages}
              </span>
              <button
                disabled={page + 1 >= result.totalPages}
                onClick={() => setPage((p) => p + 1)}
                className="rounded border border-[#D6CFC2] bg-white px-3 py-1 hover:bg-[#FAF7F2] disabled:opacity-50"
              >
                Sau
              </button>
            </div>
          )}
        </>
      )}
    </section>
  );
}
