/* Kiểu dữ liệu xác thực cán bộ. */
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
