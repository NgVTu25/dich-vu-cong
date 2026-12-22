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
