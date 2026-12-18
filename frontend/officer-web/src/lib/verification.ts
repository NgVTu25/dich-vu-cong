/* API-OFF-003: đối chiếu tờ khai với dữ liệu dân cư mới nhất (DD-SCR-OFF-002 bước 4). */
import { api } from "./api";
import type { VerificationResult } from "./types";

export function getVerification(id: string) {
  return api<VerificationResult>(`/api/applications/${encodeURIComponent(id)}/verification`);
}
