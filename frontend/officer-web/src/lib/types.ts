/* Kiểu dữ liệu xác thực cán bộ và duyệt tài khoản người dân. */
export type ThongTinNguoiDung = {
  id: string;
  tenDangNhap: string;
  hoTen: string;
  vaiTro: "CITIZEN" | "OFFICER" | "ADMIN";
  email?: string;
  soDienThoai?: string;
  donVi?: string;
};

export type KetQuaDangNhap = { token: string; hetHanLuc: string; nguoiDung: ThongTinNguoiDung };

export type KetQuaTrang<T> = {
  danhSach: T[];
  trang: number;
  kichThuoc: number;
  tongSo: number;
  tongSoTrang: number;
};

export type KetQuaDoiChieu = "MATCH" | "MISMATCH" | "EMPTY" | "NOT_FOUND";

export type TongHopDoiChieu = {
  khop: number;
  lech: number;
  rong: number;
  khongCoDuLieu: number;
};

export type MucDoiChieu = {
  doiTuong: string;
  khoa: string;
  nhan: string;
  kieu: string;
  giaTriKhai: string | null;
  giaTriDanCu: string | null;
  ketQua: KetQuaDoiChieu;
};

export type TrangThaiNguoiDung = "PENDING" | "ACTIVE" | "REJECTED";

export type TaiKhoanTomTat = {
  id: string;
  hoTen: string;
  soCccd: string;
  soDienThoai: string | null;
  email: string | null;
  ngayTao: string;
  trangThai: TrangThaiNguoiDung;
  coDuLieuDanCu: boolean;
};

export type TaiKhoan = {
  id: string;
  hoTen: string;
  soCccd: string;
  soDienThoai: string | null;
  email: string | null;
  maTinh: number | null;
  tenTinh: string | null;
  maXa: number | null;
  tenXa: string | null;
  diaChiChiTiet: string | null;
  ngayTao: string;
  trangThai: TrangThaiNguoiDung;
  tenNguoiDuyet: string | null;
  ngayDuyet: string | null;
  ghiChuDuyet: string | null;
};

export type DuLieuDanCu = {
  soCccd: string;
  hoTen: string;
  ngaySinh: string | null;
  gioiTinh: string | null;
  quocTich: string | null;
  danToc: string | null;
  queQuan: string | null;
  diaChiThuongTru: string | null;
  noiOHienTai: string | null;
  soCccdChuHo: string | null;
  hoTenChuHo: string | null;
  quanHeVoiChuHo: string | null;
};

export type TaiKhoanChiTiet = {
  taiKhoan: TaiKhoan;
  duLieuDanCu: DuLieuDanCu | null;
  tongHop: TongHopDoiChieu;
  mucDoiChieu: MucDoiChieu[];
  khopThongTinCoBan: boolean;
  truongLech: string[];
};
