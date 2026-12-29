/* Khung quyết định duyệt hoặc từ chối tài khoản (SCR-OFF-005). */
import { Alert, Button } from "@/components/ui";
import type { TaiKhoanChiTiet } from "@/lib/types";

type Props = {
  chiTiet: TaiKhoanChiTiet;
  ghiChu: string;
  loiGhiChu: string | null;
  busy: boolean;
  onDoiGhiChu: (ghiChu: string) => void;
  onQuyetDinh: (quyetDinh: "APPROVE" | "REJECT") => void;
};

export function QuyetDinhTaiKhoan({ chiTiet, ghiChu, loiGhiChu, busy, onDoiGhiChu, onQuyetDinh }: Props) {
  return (
    <section className="gov-sheet space-y-4 border-t-[3px] border-t-[#C9971A] p-5" data-testid="review-actions">
      <h2 className="text-base font-bold text-[#172030]">Quyết định phê duyệt tài khoản</h2>
      {!chiTiet.khopThongTinCoBan && (
        <Alert>
          <span data-testid="basic-info-mismatch-warning">
            Không thể phê duyệt do thông tin cơ bản không khớp dữ liệu dân cư: {chiTiet.truongLech.join(", ")}.
            Vui lòng kiểm tra hoặc từ chối tài khoản.
          </span>
        </Alert>
      )}
      <label className="block text-sm">
        <span className="mb-1 block font-semibold text-[#172030]">Lý do từ chối</span>
        <textarea
          name="ghiChu"
          rows={3}
          value={ghiChu}
          disabled={busy}
          onChange={(e) => onDoiGhiChu(e.target.value)}
          aria-invalid={loiGhiChu ? true : undefined}
          className={`w-full rounded border bg-white px-3 py-2 text-[#172030] outline-none transition-colors focus:border-[#16325C] focus:ring-2 focus:ring-[#16325C]/20 disabled:bg-[#F1F5F9] disabled:text-[#475569] ${
            loiGhiChu ? "border-[#B91C1C]" : "border-[#CBD5E1]"
          }`}
        />
        {loiGhiChu && (
          <span className="mt-1 block text-xs font-medium text-[#B91C1C]" data-testid="note-error">
            {loiGhiChu}
          </span>
        )}
      </label>
      <div className="flex flex-wrap gap-3">
        <Button
          type="button"
          data-testid="btn-approve"
          disabled={busy || !chiTiet.khopThongTinCoBan}
          onClick={() => onQuyetDinh("APPROVE")}
        >
          Duyệt
        </Button>
        <button
          type="button"
          data-testid="btn-reject"
          disabled={busy}
          onClick={() => onQuyetDinh("REJECT")}
          className="rounded border border-[#B91C1C] bg-white px-4 py-2 text-sm font-semibold text-[#B91C1C] transition-colors hover:bg-[#FEF2F2] disabled:opacity-60"
        >
          Từ chối
        </button>
      </div>
    </section>
  );
}
