/* Kiểu dữ liệu trao đổi với citizen-api (BD DinhNghiaAPI). */
export type UserInfo = {
  id: string;
  username: string;
  fullName: string;
  role: "CITIZEN" | "OFFICER" | "ADMIN";
  citizenId?: string | null;
  email?: string | null;
  phone?: string | null;
  provinceName?: string | null;
  wardName?: string | null;
  addressDetail?: string | null;
};

export type LoginResponse = { accessToken: string; expiresAt: string; user: UserInfo };

export type RequiredDocument = {
  code: string;
  name: string;
  required: boolean;
  note?: string;
  fileTypes?: string[];
  maxSizeKb?: number;
};

export type Procedure = {
  id: string;
  code: string;
  name: string;
  field: string;
  agency: string;
  processingDays: number;
  fee?: string;
  legalBasis?: string;
  description?: string;
  version: number;
  requiredDocuments: RequiredDocument[];
  formSchema?: Record<string, unknown> | null;
};

export type ApplicationStatus = "DRAFT" | "SUBMITTED" | "IN_REVIEW" | "NEED_SUPPLEMENT" | "APPROVED" | "REJECTED";

export type ApplicationFormData = Record<string, unknown>;

export type DocumentInfo = {
  id: string;
  docCode: string;
  fileName: string;
  contentType: string;
  sizeBytes: number;
  uploadedAt: string;
};

export type EventInfo = {
  action: string;
  fromStatus: ApplicationStatus | null;
  toStatus: ApplicationStatus;
  actorName: string | null;
  comment: string | null;
  createdAt: string;
};

export type ApplicationDetail = {
  id: string;
  code: string | null;
  status: ApplicationStatus;
  procedureCode: string;
  procedureName: string;
  processingDays: number;
  formVersion: number;
  formSchema: Record<string, unknown>;
  requiredDocuments: RequiredDocument[];
  formData: ApplicationFormData;
  officerNote?: string | null;
  submittedAt: string | null;
  dueDate: string | null;
  createdAt: string;
  updatedAt: string;
  documents: DocumentInfo[];
  events: EventInfo[];
};

export type ApplicationSummary = {
  id: string;
  code: string | null;
  procedureCode: string;
  procedureName: string;
  status: ApplicationStatus;
  submittedAt: string | null;
  dueDate: string | null;
  createdAt: string;
  updatedAt: string;
};

export type PageResult<T> = { items: T[]; page: number; size: number; totalItems: number; totalPages: number };

export type PrefillCond = { key: string; eq: string };
export type PrefillField = {
  key: string;
  value: unknown;
  lock?: boolean;
  prefillWhen: PrefillCond | null;
  when: PrefillCond | null;
};
export type PrefillResponse = { found: boolean; fields: PrefillField[] };
