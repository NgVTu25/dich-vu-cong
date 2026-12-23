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

export type GiayToYeuCau = {
  maGiayTo: string;
  tenGiayTo: string;
  batBuoc: boolean;
  ghiChu?: string;
  loaiTep?: string[];
  dungLuongToiDaKb?: number;
};

export type ThuTucTomTat = {
  maThuTuc: string;
  maQuocGia: string | null;
  tenThuTuc: string;
  linhVuc: string;
  coQuanGiaiQuyet: string;
  soNgayXuLy: number;
  lePhi: string | null;
  giayToYeuCau: GiayToYeuCau[];
};

export type ThuTucChiTiet = ThuTucTomTat & {
  canCuPhapLy: string | null;
  moTa: string | null;
  bieuMau: Record<string, unknown>;
};

export type TrangThaiHoSo = "DRAFT" | "SUBMITTED" | "IN_REVIEW" | "NEED_SUPPLEMENT" | "APPROVED" | "REJECTED";

export type DuLieuToKhai = Record<string, unknown>;

export type ThongTinTep = {
  id: string;
  maGiayTo: string;
  tenTep: string;
  loaiTep: string;
  dungLuong: number;
  ngayTai: string;
};

export type HoSoTomTat = { id: string; maHoSo: string | null; maThuTuc: string; trangThai: TrangThaiHoSo };

export type HoSoChiTiet = HoSoTomTat & {
  tenThuTuc: string;
  bieuMau: Record<string, unknown>;
  giayToYeuCau: GiayToYeuCau[];
  duLieuToKhai: DuLieuToKhai;
  hanGiaiQuyet: string | null;
  tepDinhKem: ThongTinTep[];
};

export type KetQuaTrang<T> = { danhSach: T[]; trang: number; kichThuoc: number; tongSo: number; tongSoTrang: number };
