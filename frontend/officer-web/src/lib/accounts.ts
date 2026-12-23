/* Gọi REST API duyệt tài khoản người dân và nhãn trạng thái tài khoản. */
import { api } from "./api";
import type { AccountDetail, AccountRow, AccountStatus, PageResult } from "./types";

export const ACCOUNT_STATUS_LABEL: Record<AccountStatus, string> = {
  PENDING: "Chờ duyệt",
  ACTIVE: "Đã duyệt",
  REJECTED: "Đã từ chối",
};

export function listAccounts(status: AccountStatus, page: number) {
  const params = new URLSearchParams({ status, page: String(page) });
  return api<PageResult<AccountRow>>(`/api/tai-khoan-cong-dan?${params}`);
}

export function getAccount(id: string) {
  return api<AccountDetail>(`/api/tai-khoan-cong-dan/${encodeURIComponent(id)}`);
}

export function reviewAccount(id: string, decision: "APPROVE" | "REJECT", note?: string) {
  return api<AccountDetail>(`/api/tai-khoan-cong-dan/${encodeURIComponent(id)}/review`, {
    method: "POST",
    body: JSON.stringify({ decision, note }),
  });
}
