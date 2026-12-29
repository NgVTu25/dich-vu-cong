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

export type KetQuaDangNhap = { hetHanLuc: string; nguoiDung: ThongTinNguoiDung };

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

export type DoiChieuHoSo = {
  idHoSo: string;
  thoiDiemDoiChieu: string;
  coAnhXa: boolean;
  tongHop: TongHopDoiChieu;
  danhSachDoiTuong: { maDoiTuong: string; nhan: string; soCccd: string | null; coDuLieu: boolean }[];
  mucDoiChieu: MucDoiChieu[];
  khopThongTinCoBan: boolean;
  truongLech: string[];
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

export type TaiKhoanCanBo = {
  id: string;
  tenDangNhap: string;
  hoTen: string;
  donVi: string | null;
  trangThai: "ACTIVE" | "LOCKED";
  ngayTao: string;
};

export type TrangThaiHoSo = "SUBMITTED" | "IN_REVIEW" | "NEED_SUPPLEMENT" | "APPROVED" | "REJECTED";

export type QuyetDinh = "APPROVE" | "REJECT" | "REQUEST_SUPPLEMENT";

export type HoSoTomTat = {
  id: string;
  maHoSo: string;
  maThuTuc: string;
  tenThuTuc: string;
  hoTenNguoiNop: string;
  soCccdNguoiNop: string;
  ngayNop: string;
  hanGiaiQuyet: string | null;
  trangThai: TrangThaiHoSo;
  tenCanBoXuLy: string | null;
};

export type GiayToYeuCau = { maGiayTo: string; tenGiayTo: string; batBuoc: boolean; ghiChu?: string };

export type ThongTinTep = { id: string; maGiayTo: string; tenTep: string; loaiTep: string; dungLuong: number; ngayTai: string };

export type SuKienHoSo = {
  thaoTac: string;
  trangThaiTruoc: TrangThaiHoSo | "DRAFT" | null;
  trangThaiSau: TrangThaiHoSo | "DRAFT";
  tenNguoiThucHien: string;
  ghiChu: string | null;
  ngayTao: string;
};

export type DuLieuToKhai = Record<string, unknown>;

export type HoSoChiTiet = HoSoTomTat & {
  bieuMau: Record<string, unknown>;
  giayToYeuCau: GiayToYeuCau[];
  duLieuToKhai: DuLieuToKhai;
  ghiChuCanBo: string | null;
  tepDinhKem: ThongTinTep[];
  lichSu: SuKienHoSo[];
};

export type BieuMauJson = Record<string, unknown>;

export type TrangThaiPhienBan = "DRAFT" | "ACTIVE" | "ARCHIVED";

export type PhienBanTomTat = {
  phienBan: number;
  trangThai: TrangThaiPhienBan;
  tenNguoiTao: string | null;
  ngayTao: string;
};

export type ThuTucBieuMau = { maThuTuc: string; tenThuTuc: string; danhSachPhienBan: PhienBanTomTat[] };

export type PhienBanChiTiet = { phienBan: number; trangThai: TrangThaiPhienBan; bieuMau: BieuMauJson };

export type ThaoTac =
  | "LOGIN_SUCCESS" | "LOGIN_FAILED" | "LOGIN_BLOCKED" | "PASSWORD_CHANGE" | "PROFILE_UPDATE"
  | "ACCOUNT_APPROVE" | "ACCOUNT_REJECT" | "ACCOUNT_AUTO_REJECT"
  | "ACCOUNT_CREATE" | "ACCOUNT_LOCK" | "ACCOUNT_UNLOCK" | "PASSWORD_RESET"
  | "APPLICATION_VIEW" | "ACCOUNT_VIEW" | "DOCUMENT_DOWNLOAD" | "APPLICATION_DELETE"
  | "APPLICATION_LIST" | "ACCOUNT_LIST" | "DOCUMENT_UPLOAD" | "DOCUMENT_DELETE"
  | "FORM_SAVE" | "FORM_ACTIVATE" | "FORM_DELETE";

export type NhatKy = {
  id: string;
  thoiDiem: string;
  thaoTac: ThaoTac;
  tenNguoiThucHien: string | null;
  vaiTroNguoiThucHien: string | null;
  loaiDoiTuong: "ACCOUNT" | "APPLICATION" | "FORM" | null;
  tenDoiTuong: string | null;
  chiTiet: string | null;
};
