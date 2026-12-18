/* Gọi API hồ sơ phía cán bộ: API-OFF-001, 002, 004, 008, 009, 010 (đối chiếu API-OFF-003 ở verification.ts). */
import { api, apiBlob } from "./api";
import type {
  ApplicationDecision,
  ApplicationDetail,
  ApplicationRow,
  AutoRejectApplicationsResult,
  DocumentInfo,
  PageResult,
} from "./types";

export function listApplications(q: { status: string; page: number; size?: number }) {
  const p = new URLSearchParams({ status: q.status, page: String(q.page), size: String(q.size ?? 20) });
  return api<PageResult<ApplicationRow>>(`/api/applications?${p}`);
}

export function getApplication(id: string) {
  return api<ApplicationDetail>(`/api/applications/${encodeURIComponent(id)}`);
}

export function fetchDocumentBlob(id: string, docId: string) {
  return apiBlob(`/api/applications/${encodeURIComponent(id)}/documents/${encodeURIComponent(docId)}`);
}

export async function downloadDocument(id: string, doc: DocumentInfo) {
  const blob = await fetchDocumentBlob(id, doc.id);
  const url = URL.createObjectURL(blob);
  const a = document.createElement("a");
  a.href = url;
  a.download = doc.fileName;
  document.body.appendChild(a);
  a.click();
  a.remove();
  URL.revokeObjectURL(url);
}

export function receiveApplication(id: string) {
  return api<ApplicationDetail>(`/api/applications/${encodeURIComponent(id)}/receive`, { method: "POST" });
}

export function decideApplication(id: string, decision: ApplicationDecision, note?: string) {
  return api<ApplicationDetail>(`/api/applications/${encodeURIComponent(id)}/decision`, {
    method: "POST",
    body: JSON.stringify({ decision, note }),
  });
}

export function autoRejectMismatchedApplications() {
  return api<AutoRejectApplicationsResult>("/api/applications/auto-reject-mismatch", { method: "POST" });
}
