/* Nhãn màu của trạng thái hồ sơ. */
import { NHAN_TRANG_THAI_HO_SO } from "@/lib/ho-so";
import type { TrangThaiHoSo } from "@/lib/types";

const MAU: Record<TrangThaiHoSo, string> = {
  DRAFT: "bg-[#F5F2EB] text-[#57534E] border-[#D6CFC2]",
  SUBMITTED: "bg-[#EFF6FF] text-[#1E40AF] border-[#BFDBFE]",
  IN_REVIEW: "bg-[#FEFCE8] text-[#92400E] border-[#FDE68A]",
  NEED_SUPPLEMENT: "bg-[#FFF7ED] text-[#9A3412] border-[#FED7AA]",
  APPROVED: "bg-[#F0FDF4] text-[#166534] border-[#BBF7D0]",
  REJECTED: "bg-[#FEF2F2] text-[#991B1B] border-[#FECACA]",
};

export function NhanTrangThai({ trangThai }: { trangThai: TrangThaiHoSo }) {
  return (
    <span
      data-testid="status-badge"
      className={`inline-block rounded border px-2 py-0.5 text-xs font-semibold whitespace-nowrap ${MAU[trangThai]}`}
    >
      {NHAN_TRANG_THAI_HO_SO[trangThai]}
    </span>
  );
}
