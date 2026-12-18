/* Nhãn trạng thái tài khoản (SCR-OFF-004 mục 1). */
import type { AccountStatus } from "@/lib/types";

export const ACCOUNT_STATUS_LABEL: Record<AccountStatus, string> = {
  PENDING: "Chờ duyệt",
  ACTIVE: "Đã duyệt",
  REJECTED: "Đã từ chối",
};
