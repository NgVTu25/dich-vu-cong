/* Kiểu dữ liệu xác thực công dân. */
export type UserInfo = {
  id: string;
  username: string;
  fullName: string;
  role: "CITIZEN" | "OFFICER" | "ADMIN";
  citizenId?: string;
  email?: string;
  phone?: string;
  provinceCode?: number;
  provinceName?: string;
  wardCode?: number;
  wardName?: string;
  addressDetail?: string;
};

export type LoginResponse = { accessToken: string; expiresAt: string; user: UserInfo };
