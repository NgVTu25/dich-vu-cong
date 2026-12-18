/* Gọi API duyệt tài khoản người dân: API-OFF-005, 006, 007, 011 (DD-SCR-OFF-004, 005). */
import { api } from "./api";
import type { AccountDetail, AccountRow, AutoRejectAccountsResult, PageResult } from "./types";

export function listAccounts(q: { status: string; page: number; size?: number }) {
  const p = new URLSearchParams({ status: q.status, page: String(q.page), size: String(q.size ?? 20) });
  return api<PageResult<AccountRow>>(`/api/citizen-accounts?${p}`);
}

export function getAccount(id: string) {
  return api<AccountDetail>(`/api/citizen-accounts/${encodeURIComponent(id)}`);
}

export function reviewAccount(id: string, decision: "APPROVE" | "REJECT", note?: string) {
  return api<AccountDetail>(`/api/citizen-accounts/${encodeURIComponent(id)}/review`, {
    method: "POST",
    body: JSON.stringify({ decision, note }),
  });
}

export function autoRejectMismatchedAccounts() {
  return api<AutoRejectAccountsResult>("/api/citizen-accounts/auto-reject-mismatch", { method: "POST" });
}
