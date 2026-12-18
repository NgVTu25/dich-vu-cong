/* Nhãn và màu trạng thái hồ sơ (QA-26). */
import type { ApplicationStatus } from "@/lib/types";

export const STATUS_LABEL: Record<ApplicationStatus, string> = {
  DRAFT: "Nháp",
  SUBMITTED: "Đã nộp",
  IN_REVIEW: "Đang xử lý",
  NEED_SUPPLEMENT: "Cần sửa",
  APPROVED: "Đã duyệt",
  REJECTED: "Từ chối",
};

const STATUS_CLASS: Record<ApplicationStatus, string> = {
  DRAFT: "bg-[#F1F5F9] text-[#475569] border-[#CBD5E1]",
  SUBMITTED: "bg-[#EFF6FF] text-[#1E40AF] border-[#BFDBFE]",
  IN_REVIEW: "bg-[#FEFCE8] text-[#92400E] border-[#FDE68A]",
  NEED_SUPPLEMENT: "bg-[#FFF7ED] text-[#9A3412] border-[#FED7AA]",
  APPROVED: "bg-[#F0FDF4] text-[#166534] border-[#BBF7D0]",
  REJECTED: "bg-[#FEF2F2] text-[#991B1B] border-[#FECACA]",
};

export function StatusBadge({ status }: { status: ApplicationStatus }) {
  return (
    <span
      data-testid="status-badge"
      className={`inline-block rounded border px-2 py-0.5 text-xs font-semibold ${STATUS_CLASS[status]}`}
    >
      {STATUS_LABEL[status]}
    </span>
  );
}
