/* Phân trang Trước / Sau (SCR-OFF-001 mục 3, SCR-OFF-004 mục 3). */
export function Pager({ page, totalPages, onChange }: { page: number; totalPages: number; onChange: (p: number) => void }) {
  if (totalPages <= 1) return null;
  return (
    <div className="flex items-center gap-3 text-sm text-[#334155]">
      <button
        className="rounded border border-[#CBD5E1] bg-white px-3 py-1 font-medium hover:bg-[#EEF2F7] disabled:opacity-50"
        disabled={page <= 0}
        onClick={() => onChange(page - 1)}
      >
        Trước
      </button>
      <span className="tabular-nums">
        Trang {page + 1} / {totalPages}
      </span>
      <button
        className="rounded border border-[#CBD5E1] bg-white px-3 py-1 font-medium hover:bg-[#EEF2F7] disabled:opacity-50"
        disabled={page + 1 >= totalPages}
        onClick={() => onChange(page + 1)}
      >
        Sau
      </button>
    </div>
  );
}
