/* Thông tin đăng ký và dữ liệu dân cư của tài khoản đang duyệt (SCR-OFF-005). */
import { formatDate, formatDateTime } from "@/lib/format";
import { msg } from "@/lib/messages";
import { NHAN_TRANG_THAI } from "@/lib/tai-khoan";
import type { TaiKhoanChiTiet } from "@/lib/types";

const GIOI_TINH: Record<string, string> = { NAM: "Nam", NU: "Nữ", KHAC: "Khác" };
const QUAN_HE: Record<string, string> = {
  CHU_HO: "Chủ hộ",
  VO_CHONG: "Vợ/chồng",
  CON: "Con",
  BO_ME: "Bố/mẹ",
  ANH_CHI_EM: "Anh/chị/em",
  ONG_BA: "Ông/bà",
  CHAU: "Cháu",
  O_THUE_NHO: "Ở thuê/ở nhờ",
  KHAC: "Khác",
};
function Row({ label, children }: { label: string; children: React.ReactNode }) {
  return (
    <>
      <dt className="font-medium text-[#475569]">{label}</dt>
      <dd className="text-[#172030]">{children || "—"}</dd>
    </>
  );
}

export function ThongTinTaiKhoan({ chiTiet }: { chiTiet: TaiKhoanChiTiet }) {
  const { taiKhoan: a, duLieuDanCu: r } = chiTiet;
  const chuHo = !r?.soCccdChuHo
    ? ""
    : r.soCccdChuHo === r.soCccd
      ? "Đứng tên chủ hộ"
      : `${r.hoTenChuHo ?? ""} (${r.soCccdChuHo})`.trim();

  return (
    <>
      <section className="gov-sheet p-5">
        <h2 className="mb-3 border-l-4 border-l-[#16325C] pl-2.5 text-base font-bold text-[#16325C]">
          Thông tin đăng ký
        </h2>
        <dl className="grid gap-x-6 gap-y-2 text-sm md:grid-cols-[180px_1fr]" data-testid="account-info">
          <Row label="Họ tên">{a.hoTen}</Row>
          <Row label="Số CCCD">{a.soCccd}</Row>
          <Row label="Điện thoại">{a.soDienThoai}</Row>
          <Row label="Email">{a.email}</Row>
          <Row label="Địa chỉ liên hệ">{[a.diaChiChiTiet, a.tenXa, a.tenTinh].filter(Boolean).join(", ")}</Row>
          <Row label="Ngày đăng ký">{formatDateTime(a.ngayTao)}</Row>
          <Row label="Trạng thái">
            <span data-testid="account-status" className="font-semibold">
              {NHAN_TRANG_THAI[a.trangThai]}
            </span>
          </Row>
          {a.trangThai !== "PENDING" && (
            <>
              <Row label="Người duyệt">{a.tenNguoiDuyet}</Row>
              <Row label="Thời điểm duyệt">{formatDateTime(a.ngayDuyet)}</Row>
              <Row label="Lý do / ghi chú">{a.ghiChuDuyet}</Row>
            </>
          )}
        </dl>
      </section>

      <section className="gov-sheet p-5" data-testid="registry-info">
        <h2 className="mb-3 border-l-4 border-l-[#16325C] pl-2.5 text-base font-bold text-[#16325C]">Dữ liệu dân cư</h2>
        {r ? (
          <dl className="grid gap-x-6 gap-y-2 text-sm md:grid-cols-[180px_1fr]">
            <Row label="Họ tên">{r.hoTen}</Row>
            <Row label="Ngày sinh">{formatDate(r.ngaySinh)}</Row>
            <Row label="Giới tính">{r.gioiTinh ? (GIOI_TINH[r.gioiTinh] ?? r.gioiTinh) : ""}</Row>
            <Row label="Quê quán">{r.queQuan}</Row>
            <Row label="Thường trú">{r.diaChiThuongTru}</Row>
            <Row label="Nơi ở hiện tại">{r.noiOHienTai}</Row>
            <Row label="Chủ hộ">{chuHo}</Row>
            <Row label="Quan hệ với chủ hộ">
              {r.quanHeVoiChuHo ? (QUAN_HE[r.quanHeVoiChuHo] ?? r.quanHeVoiChuHo) : ""}
            </Row>
          </dl>
        ) : (
          <p
            role="status"
            className="rounded border border-[#FDE68A] bg-[#FEFCE8] px-3.5 py-2.5 text-sm text-[#92400E]"
          >
            {msg("MSG-I004", "số CCCD này")}
          </p>
        )}
      </section>
    </>
  );
}
