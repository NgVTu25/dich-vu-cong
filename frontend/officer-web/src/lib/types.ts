/* Kiểu dữ liệu trao đổi với officer-api (BD DinhNghiaAPI). */
export type UserInfo = {
  id: string;
  username: string;
  fullName: string;
  role: "CITIZEN" | "OFFICER" | "ADMIN";
  citizenId?: string | null;
  email?: string | null;
  phone?: string | null;
  agency?: string | null;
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

export type ApplicationStatus = "DRAFT" | "SUBMITTED" | "IN_REVIEW" | "NEED_SUPPLEMENT" | "APPROVED" | "REJECTED";
export type ApplicationDecision = "APPROVE" | "REJECT" | "REQUEST_SUPPLEMENT";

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

export type ApplicationRow = {
  id: string;
  code: string;
  procedureCode: string;
  procedureName: string;
  applicantName: string;
  applicantCitizenId: string;
  submittedAt: string | null;
  dueDate: string | null;
  status: ApplicationStatus;
  assigneeName?: string | null;
};

export type ApplicationDetail = {
  id: string;
  code: string;
  status: ApplicationStatus;
  procedureCode: string;
  procedureName: string;
  processingDays: number;
  formVersion: number;
  formSchema: Record<string, unknown>;
  requiredDocuments: RequiredDocument[];
  formData: ApplicationFormData;
  submittedAt: string | null;
  dueDate: string | null;
  createdAt: string;
  updatedAt: string;
  applicantName: string;
  applicantCitizenId: string;
  assigneeId?: string | null;
  assigneeName?: string | null;
  officerNote?: string | null;
  documents: DocumentInfo[];
  events: EventInfo[];
};

export type PageResult<T> = { items: T[]; page: number; size: number; totalItems: number; totalPages: number };

export type VerificationResultKind = "MATCH" | "MISMATCH" | "EMPTY" | "NOT_FOUND";
export type VerificationSummary = { match: number; mismatch: number; empty: number; notFound: number };
export type VerificationSubject = { name: string; label: string; citizenId: string | null; found: boolean };
export type VerificationItem = {
  subject: string;
  key: string;
  label: string;
  type: string;
  submitted: string | null;
  registry: string | null;
  result: VerificationResultKind;
};
export type VerificationResult = {
  applicationId: string;
  checkedAt: string;
  applicable: boolean;
  summary: VerificationSummary;
  subjects: VerificationSubject[];
  items: VerificationItem[];
  basicInfoMatched?: boolean;
  basicInfoMismatches?: string[];
};

export type AutoRejectApplicationsResult = {
  checkedCount: number;
  rejectedCount: number;
  rejectedCodes: string[];
};

export type AccountStatus = "PENDING" | "ACTIVE" | "REJECTED";
export type AccountRow = {
  id: string;
  fullName: string;
  citizenId: string;
  phone: string | null;
  email: string | null;
  createdAt: string;
  status: AccountStatus;
  inRegistry: boolean;
};
export type Account = {
  id: string;
  fullName: string;
  citizenId: string;
  phone: string | null;
  email: string | null;
  provinceCode: number | null;
  provinceName: string | null;
  wardCode: number | null;
  wardName: string | null;
  addressDetail: string | null;
  createdAt: string;
  status: AccountStatus;
  reviewedByName: string | null;
  reviewedAt: string | null;
  reviewNote: string | null;
};
export type Registry = {
  citizenId: string;
  fullName: string;
  dateOfBirth: string | null;
  gender: string | null;
  nationality: string | null;
  ethnicity: string | null;
  placeOfOrigin: string | null;
  permanentAddress: string | null;
  currentAddress: string | null;
  householdHeadCitizenId: string | null;
  householdHeadName: string | null;
  relationToHead: string | null;
};
export type AccountDetail = {
  account: Account;
  registry: Registry | null;
  summary: VerificationSummary;
  items: VerificationItem[];
  basicInfoMatched?: boolean;
  basicInfoMismatches?: string[];
};

export type AutoRejectAccountsResult = {
  checkedCount: number;
  rejectedCount: number;
  rejectedCitizenIds: string[];
};
