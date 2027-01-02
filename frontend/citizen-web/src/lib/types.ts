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

export type KetQuaDangNhap = { hetHanLuc: string; nguoiDung: ThongTinNguoiDung };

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
  phienBanBieuMau: number;
  choLuuNhap: boolean;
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
  /** Chỉ có ở tệp còn nằm trong trình duyệt, chưa gửi lên máy chủ. */
  tep?: File;
};

export type HoSoTomTat = {
  id: string;
  ngaySua: string;
  maHoSo: string | null;
  maThuTuc: string;
  tenThuTuc: string;
  trangThai: TrangThaiHoSo;
  ngayNop: string | null;
  hanGiaiQuyet: string | null;
  choLuuNhap: boolean;
};

export type SuKienHoSo = {
  thaoTac: string;
  trangThaiSau: TrangThaiHoSo;
  tenNguoiThucHien: string;
  ghiChu: string | null;
  ngayTao: string;
};

export type HoSoChiTiet = HoSoTomTat & {
  phienBanBieuMau: number;
  bieuMau: Record<string, unknown>;
  giayToYeuCau: GiayToYeuCau[];
  duLieuToKhai: DuLieuToKhai;
  tepDinhKem: ThongTinTep[];
  lichSu: SuKienHoSo[];
};

export type KetQuaTrang<T> = { danhSach: T[]; trang: number; kichThuoc: number; tongSo: number; tongSoTrang: number };
