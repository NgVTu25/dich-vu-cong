/* Kiểu dữ liệu xác thực công dân. */
export type ThongTinNguoiDung = {
  id: string;
  tenDangNhap: string;
  hoTen: string;
  vaiTro: "CITIZEN" | "OFFICER" | "ADMIN";
  soCccd?: string;
  email?: string;
  soDienThoai?: string;
  maTinh?: number;
  tenTinh?: string;
  maXa?: number;
  tenXa?: string;
  diaChiChiTiet?: string;
};

export type KetQuaDangNhap = { token: string; hetHanLuc: string; nguoiDung: ThongTinNguoiDung };
