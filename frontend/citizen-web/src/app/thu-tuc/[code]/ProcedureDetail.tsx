/* Chi tiết một thủ tục: thông tin chung, giấy tờ cần nộp và nút nộp hồ sơ. */
"use client";

import Link from "next/link";
import { use, useEffect, useState } from "react";
import { api } from "@/lib/api";
import type { Procedure } from "@/lib/types";
import { Alert } from "@/components/ui";
import { useAuth } from "@/components/AuthProvider";

export function ProcedureDetail({ params }: { params: Promise<{ code: string }> }) {
  const { code } = use(params);
  const { user } = useAuth();
  const [procedure, setProcedure] = useState<Procedure | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    api<Procedure>(`/api/procedures/${code}`)
      .then(setProcedure)
      .catch((e: Error) => setError(e.message));
  }, [code]);

  if (error) return <Alert>{error}</Alert>;
  if (!procedure) return <p className="text-sm text-[#57534E]">Đang tải...</p>;

  return (
    <article className="space-y-5">
      <Link href="/" className="inline-block text-sm font-medium text-[#8B1515] hover:underline">
        ← Danh mục thủ tục
      </Link>

      <div className="gov-sheet border-t-[3px] border-t-[#A61C1C] p-5 sm:p-6">
        <span className="inline-block rounded border border-[#E7D8C5] bg-[#FAF5EF] px-2 py-0.5 text-[11px] font-semibold uppercase tracking-wide text-[#7A1111]">
          {procedure.field}
        </span>
        <h1 className="font-official mt-2 text-2xl font-bold text-[#1C1917] sm:text-3xl">{procedure.name}</h1>

        <dl className="mt-4 grid gap-x-6 gap-y-2.5 border-t border-[#E2DCD0] pt-4 text-sm md:grid-cols-[190px_1fr]">
          <dt className="font-semibold text-[#57534E]">Lĩnh vực</dt>
          <dd>{procedure.field}</dd>
          <dt className="font-semibold text-[#57534E]">Cơ quan giải quyết</dt>
          <dd>{procedure.agency}</dd>
          <dt className="font-semibold text-[#57534E]">Thời hạn giải quyết</dt>
          <dd className="tabular-nums font-semibold">{procedure.processingDays} ngày làm việc</dd>
          <dt className="font-semibold text-[#57534E]">Phí, lệ phí</dt>
          <dd>{procedure.fee}</dd>
          <dt className="font-semibold text-[#57534E]">Căn cứ pháp lý</dt>
          <dd>{procedure.legalBasis}</dd>
          <dt className="font-semibold text-[#57534E]">Mô tả</dt>
          <dd className="leading-relaxed text-[#44403C]">{procedure.description}</dd>
        </dl>
      </div>

      <section className="gov-sheet p-5">
        <h2 className="mb-3 border-l-3 border-l-[#A61C1C] pl-2.5 text-base font-bold text-[#7A1111]">
          Thành phần hồ sơ cần đính kèm
        </h2>
        {procedure.requiredDocuments.length === 0 ? (
          <p className="text-sm text-[#57534E]">Thủ tục này không yêu cầu giấy tờ đính kèm.</p>
        ) : (
          <ul className="list-disc space-y-1.5 pl-5 text-sm text-[#1C1917]" data-testid="required-docs">
            {procedure.requiredDocuments.map((d) => (
              <li key={d.code}>
                {d.name}{" "}
                {d.required ? (
                  <b className="text-[#A61C1C]">(bắt buộc)</b>
                ) : (
                  <i className="text-[#57534E]">{d.note ? `(${d.note})` : "(nếu có)"}</i>
                )}
              </li>
            ))}
          </ul>
        )}
      </section>

      <div className="gov-sheet flex flex-wrap items-center justify-between gap-3 bg-[#FAF7F2] p-5 text-sm text-[#44403C]">
        {user ? (
          <>
            <span>Sẵn sàng kê khai? Thông tin định danh của bạn sẽ được tự động điền vào tờ khai.</span>
            <Link
              href={`/thu-tuc/${procedure.code}/nop-ho-so`}
              className="inline-block rounded border border-[#8B1515] bg-[#A61C1C] px-5 py-2.5 font-semibold text-white transition-colors hover:bg-[#851414]"
              data-testid="start-submit"
            >
              Nộp hồ sơ trực tuyến
            </Link>
          </>
        ) : (
          <span>
            Vui lòng{" "}
            <Link href="/dang-nhap" className="font-semibold text-[#A61C1C] underline">
              đăng nhập
            </Link>{" "}
            để nộp hồ sơ trực tuyến.
          </span>
        )}
      </div>
    </article>
  );
}
