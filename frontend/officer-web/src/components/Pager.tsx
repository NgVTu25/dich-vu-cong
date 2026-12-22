/* Điều hướng phân trang Trước / Sau cho bảng danh sách nghiệp vụ. */
export function Pager({
  page,
  totalPages,
  onChange,
}: {
  page: number;
  totalPages: number;
  onChange: (page: number) => void;
}) {
  if (totalPages <= 1 && page === 0) return null;
  return (
    <div className="flex items-center gap-3 text-sm text-[#475569]">
      <button
        type="button"
        className="rounded border border-[#CBD5E1] bg-white px-3 py-1 font-medium text-[#172030] transition-colors hover:bg-[#F1F5F9] disabled:opacity-50"
        disabled={page <= 0}
        onClick={() => onChange(page - 1)}
      >
        Trước
      </button>
      <span className="tabular-nums">
        Trang {page + 1} / {totalPages}
      </span>
      <button
        type="button"
        className="rounded border border-[#CBD5E1] bg-white px-3 py-1 font-medium text-[#172030] transition-colors hover:bg-[#F1F5F9] disabled:opacity-50"
        disabled={page + 1 >= totalPages}
        onClick={() => onChange(page + 1)}
      >
        Sau
      </button>
    </div>
  );
}
