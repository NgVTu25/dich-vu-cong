/* Gọi API hồ sơ API-CIT-002..009 (DD-SCR-CIT-003..005). Mỗi hàm ứng với một endpoint. */
import { api, apiBlob } from "./api";
import type {
  ApplicationDetail,
  ApplicationFormData,
  ApplicationStatus,
  ApplicationSummary,
  DocumentInfo,
  PageResult,
} from "./types";

export function createDraft(procedureCode: string, formData: ApplicationFormData) {
  return api<ApplicationDetail>("/api/applications", {
    method: "POST",
    body: JSON.stringify({ procedureCode, formData }),
  });
}

export function saveDraft(id: string, formData: ApplicationFormData) {
  return api<ApplicationDetail>(`/api/applications/${id}`, {
    method: "PUT",
    body: JSON.stringify({ formData }),
  });
}

export function uploadDocument(id: string, docCode: string, file: File) {
  const body = new FormData();
  body.append("docCode", docCode);
  body.append("file", file);
  return api<DocumentInfo>(`/api/applications/${id}/documents`, { method: "POST", body });
}

export function deleteDocument(id: string, docId: string) {
  return api<void>(`/api/applications/${id}/documents/${docId}`, { method: "DELETE" });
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

export function submitApplication(id: string) {
  return api<ApplicationDetail>(`/api/applications/${id}/submit`, { method: "POST" });
}

export function listMyApplications(params: {
  status?: ApplicationStatus;
  procedureCode?: string;
  page?: number;
  size?: number;
}) {
  const q = new URLSearchParams();
  if (params.status) q.set("status", params.status);
  if (params.procedureCode) q.set("procedureCode", params.procedureCode);
  q.set("page", String(params.page ?? 0));
  q.set("size", String(params.size ?? 20));
  return api<PageResult<ApplicationSummary>>(`/api/applications?${q}`);
}

export function getApplication(id: string) {
  return api<ApplicationDetail>(`/api/applications/${id}`);
}
