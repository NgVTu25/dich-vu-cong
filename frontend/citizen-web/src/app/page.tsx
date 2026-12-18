/* Trang chủ: danh mục thủ tục hành chính (lấy từ GET /api/procedures, không cần đăng nhập). */
"use client";

import Link from "next/link";
import { useEffect, useState } from "react";
import { api } from "@/lib/api";
import type { Procedure } from "@/lib/types";
import { Alert } from "@/components/ui";

export default function HomePage() {
  const [procedures, setProcedures] = useState<Procedure[] | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    api<Procedure[]>("/api/procedures")
      .then(setProcedures)
      .catch((e: Error) => setError(e.message));
  }, []);

  return (
    <div className="space-y-6">
      <section className="gov-sheet border-t-[3px] border-t-[#A61C1C] p-5 sm:p-6">
        <div className="flex flex-col gap-4 md:flex-row md:items-center md:justify-between">
          <div className="max-w-2xl space-y-1.5">
            <h1 className="font-official text-2xl font-bold text-[#7A1111] sm:text-3xl">
              Danh mục thủ tục hành chính
            </h1>
            <p className="text-sm leading-relaxed text-[#44403C]">
              Tra cứu thành phần hồ sơ, điền tờ khai trực tuyến từ dữ liệu dân cư và theo dõi tiến độ giải quyết hồ sơ
              hành chính công.
            </p>
          </div>
          <Link
            href="/ho-so"
            className="inline-flex shrink-0 items-center justify-center rounded border border-[#A61C1C] bg-[#FAF5EF] px-4 py-2 text-sm font-semibold text-[#8B1515] transition-colors hover:bg-[#F3E7D8]"
          >
            Tra cứu hồ sơ của tôi
          </Link>
        </div>

        <ol className="mt-5 grid gap-3 border-t border-[#E2DCD0] pt-4 text-xs text-[#44403C] sm:grid-cols-3 sm:text-sm">
          <li className="flex items-start gap-2.5">
            <span className="flex h-6 w-6 shrink-0 items-center justify-center rounded-full bg-[#A61C1C] text-xs font-bold text-white">
              1
            </span>
            <div>
              <p className="font-semibold text-[#1C1917]">Chọn thủ tục</p>
              <p className="text-xs text-[#57534E]">Xem cơ quan tiếp nhận, thời hạn và giấy tờ cần chuẩn bị.</p>
            </div>
          </li>
          <li className="flex items-start gap-2.5">
            <span className="flex h-6 w-6 shrink-0 items-center justify-center rounded-full bg-[#A61C1C] text-xs font-bold text-white">
              2
            </span>
            <div>
              <p className="font-semibold text-[#1C1917]">Kê khai & đính kèm</p>
              <p className="text-xs text-[#57534E]">Thông tin công dân được tự động điền và khóa theo dữ liệu gốc.</p>
            </div>
          </li>
          <li className="flex items-start gap-2.5">
            <span className="flex h-6 w-6 shrink-0 items-center justify-center rounded-full bg-[#A61C1C] text-xs font-bold text-white">
              3
            </span>
            <div>
              <p className="font-semibold text-[#1C1917]">Nộp & theo dõi</p>
              <p className="text-xs text-[#57534E]">Nhận mã hồ sơ, hạn trả kết quả và xem lịch sử xử lý.</p>
            </div>
          </li>
        </ol>
      </section>

      {error && <Alert>Không tải được danh mục: {error}</Alert>}
      {!procedures && !error && <p className="text-sm text-[#57534E]">Đang tải danh mục thủ tục...</p>}

      <ul className="grid gap-4 md:grid-cols-3" data-testid="procedure-list">
        {procedures?.map((p) => (
          <li
            key={p.code}
            className="gov-sheet flex flex-col border-l-4 border-l-[#A61C1C] p-5 transition-colors hover:border-[#C9BFA9]"
          >
            <div className="flex items-center justify-between gap-2">
              <span className="inline-block rounded border border-[#E7D8C5] bg-[#FAF5EF] px-2 py-0.5 text-[11px] font-semibold uppercase tracking-wide text-[#7A1111]">
                {p.field}
              </span>
            </div>
            <h2 className="mt-2.5 text-lg font-bold leading-snug text-[#1C1917]">{p.name}</h2>
            <dl className="mt-3 space-y-1.5 border-t border-[#EFECE6] pt-3 text-sm text-[#44403C]">
              <div>
                <dt className="text-xs font-medium text-[#78716C]">Cơ quan giải quyết</dt>
                <dd>{p.agency}</dd>
              </div>
              <div className="flex items-baseline justify-between gap-2">
                <dt className="text-xs font-medium text-[#78716C]">Thời hạn giải quyết</dt>
                <dd className="tabular-nums font-semibold text-[#1C1917]">{p.processingDays} ngày làm việc</dd>
              </div>
              {p.fee && (
                <div className="flex items-baseline justify-between gap-2">
                  <dt className="text-xs font-medium text-[#78716C]">Lệ phí</dt>
                  <dd className="text-right text-xs font-medium text-[#44403C]">{p.fee}</dd>
                </div>
              )}
            </dl>
            <Link
              href={`/thu-tuc/${p.code}`}
              className="mt-5 inline-flex items-center justify-between rounded border border-[#E2DCD0] bg-[#FAF7F2] px-3.5 py-2 text-sm font-semibold text-[#8B1515] transition-colors hover:border-[#A61C1C] hover:bg-[#A61C1C] hover:text-white"
            >
              <span>Xem chi tiết và nộp hồ sơ</span>
              <span aria-hidden="true">→</span>
            </Link>
          </li>
        ))}
      </ul>
    </div>
  );
}
