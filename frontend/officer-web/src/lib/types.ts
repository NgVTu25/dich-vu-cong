/* Kiểu dữ liệu xác thực cán bộ và duyệt tài khoản người dân. */
export type UserInfo = {
  id: string;
  username: string;
  fullName: string;
  role: "CITIZEN" | "OFFICER" | "ADMIN";
  email?: string;
  phone?: string;
  agency?: string;
};

export type LoginResponse = { accessToken: string; expiresAt: string; user: UserInfo };

export type PageResult<T> = {
  items: T[];
  page: number;
  size: number;
  totalItems: number;
  totalPages: number;
};

export type VerificationResultKind = "MATCH" | "MISMATCH" | "EMPTY" | "NOT_FOUND";

export type VerificationSummary = {
  match: number;
  mismatch: number;
  empty: number;
  notFound: number;
};

export type VerificationItem = {
  subject: string;
  key: string;
  label: string;
  type: string;
  submitted: string | null;
  registry: string | null;
  result: VerificationResultKind;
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
  basicInfoMatched: boolean;
  basicInfoMismatches: string[];
};
