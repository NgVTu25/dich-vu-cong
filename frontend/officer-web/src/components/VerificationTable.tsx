/* Bảng tổng hợp và chi tiết kết quả đối chiếu thông tin với dữ liệu dân cư. */
import type { VerificationItem, VerificationResultKind, VerificationSummary } from "@/lib/types";

const RESULT_STYLE: Record<VerificationResultKind, { label: string; row: string; badge: string }> = {
  MATCH: { label: "Khớp", row: "", badge: "font-semibold text-[#166534]" },
  MISMATCH: { label: "Lệch", row: "bg-[#FEF2F2]", badge: "font-semibold text-[#B91C1C]" },
  EMPTY: { label: "Không khai", row: "", badge: "text-[#475569]" },
  NOT_FOUND: { label: "Không có dữ liệu", row: "bg-[#FEFCE8]", badge: "font-medium text-[#92400E]" },
};

export function VerificationSummaryLine({ summary }: { summary: VerificationSummary }) {
  return (
    <p
      className="rounded border border-[#D8E0EA] bg-[#F8FAFC] px-3.5 py-2 text-sm font-medium text-[#172030] tabular-nums"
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
        <thead className="border-b border-[#D8E0EA] bg-[#F1F5F9] text-left text-xs font-bold uppercase tracking-wide text-[#475569]">
          <tr>
            <th className="px-3 py-2">Trường</th>
            <th className="px-3 py-2">Trên tờ khai</th>
            <th className="px-3 py-2">Dữ liệu dân cư</th>
            <th className="px-3 py-2">Kết quả</th>
          </tr>
        </thead>
        <tbody className="divide-y divide-[#D8E0EA]">
          {items.length === 0 ? (
            <tr>
              <td colSpan={4} className="px-3 py-3 text-center text-[#475569]">
                Không có mục đối chiếu.
              </td>
            </tr>
          ) : (
            items.map((item) => (
              <tr
                key={`${item.subject}.${item.key}`}
                className={RESULT_STYLE[item.result].row}
                data-testid="verification-row"
                data-result={item.result}
              >
                <td className="px-3 py-2 font-medium text-[#172030]">{item.label}</td>
                <td className="px-3 py-2 text-[#172030]">{item.submitted ?? "—"}</td>
                <td className="px-3 py-2 text-[#172030]">{item.registry ?? "—"}</td>
                <td className={`px-3 py-2 whitespace-nowrap ${RESULT_STYLE[item.result].badge}`}>
                  {RESULT_STYLE[item.result].label}
                </td>
              </tr>
            ))
          )}
        </tbody>
      </table>
    </div>
  );
}
