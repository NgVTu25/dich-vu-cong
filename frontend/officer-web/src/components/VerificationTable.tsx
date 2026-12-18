/*
 * Bảng đối chiếu với dữ liệu dân cư: Khớp, Lệch, Không khai, Không có dữ liệu (DD-SCR-OFF-002 bước 6, 8;
 * SCR-OFF-005 mục 3).
 */
import type { VerificationItem, VerificationResultKind, VerificationSummary } from "@/lib/types";

const RESULT: Record<VerificationResultKind, { label: string; row: string; badge: string }> = {
  MATCH: { label: "Khớp", row: "", badge: "font-semibold text-[#166534]" },
  MISMATCH: { label: "Lệch", row: "bg-[#FEF2F2]", badge: "font-semibold text-[#B91C1C]" },
  EMPTY: { label: "Không khai", row: "", badge: "text-[#64748B]" },
  NOT_FOUND: { label: "Không có dữ liệu", row: "bg-[#FEFCE8]", badge: "font-medium text-[#92400E]" },
};

export function VerificationSummaryLine({ summary }: { summary: VerificationSummary }) {
  return (
    <p
      className="rounded border border-[#D8E0EA] bg-[#F8FAFC] px-3.5 py-2 text-sm font-medium text-[#1E293B] tabular-nums"
      data-testid="verification-summary"
    >
      Khớp {summary.match} · Lệch {summary.mismatch} · Không khai {summary.empty} · Không có dữ liệu {summary.notFound}
    </p>
  );
}

export function VerificationTable({ items }: { items: VerificationItem[] }) {
  return (
    <div className="overflow-x-auto rounded border border-[#D8E0EA] bg-white">
      <table className="w-full text-sm" data-testid="verification-table">
        <thead className="border-b border-[#D8E0EA] bg-[#EDF1F7] text-left text-xs font-bold uppercase tracking-wide text-[#334155]">
          <tr>
            <th className="px-3 py-2">Trường</th>
            <th className="px-3 py-2">Trên tờ khai</th>
            <th className="px-3 py-2">Dữ liệu dân cư</th>
            <th className="px-3 py-2">Kết quả</th>
          </tr>
        </thead>
        <tbody className="divide-y divide-[#E2E8F0]">
          {items.map((i) => (
            <tr
              key={`${i.subject}.${i.key}`}
              className={RESULT[i.result].row}
              data-testid="verification-row"
              data-result={i.result}
            >
              <td className="px-3 py-2 font-medium text-[#1E293B]">{i.label}</td>
              <td className="px-3 py-2 text-[#172030]">{i.submitted ?? "—"}</td>
              <td className="px-3 py-2 text-[#172030]">{i.registry ?? "—"}</td>
              <td className={`px-3 py-2 whitespace-nowrap ${RESULT[i.result].badge}`}>{RESULT[i.result].label}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}
