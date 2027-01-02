/* Trang nhật ký thao tác (SCR-OFF-010), chỉ ADMIN. */
"use client";

import { useEffect, useState } from "react";
import { useRequireAuth } from "@/components/AuthProvider";
import { Pager } from "@/components/Pager";
import { Alert, Button } from "@/components/ui";
import { ApiError } from "@/lib/api";
import { formatDateTimeSeconds, layHomNay } from "@/lib/format";
import { msg } from "@/lib/messages";
import { layNhatKy, NHAN_THAO_TAC, nhanChiTiet, type BoLocNhatKy } from "@/lib/nhat-ky";
import type { KetQuaTrang, NhatKy } from "@/lib/types";

type LoiLoc = Partial<Record<"nguoi" | "tuNgay" | "denNgay", string>>;
type DaTai = { boLoc: BoLocNhatKy; trang: number; duLieu: KetQuaTrang<NhatKy> | null; loi: string | null };

const O_NHAP =
  "block w-full rounded border border-[#CBD5E1] bg-white px-2.5 py-1.5 text-sm text-[#172030] outline-none focus:border-[#16325C] focus:ring-2 focus:ring-[#16325C]/20";

function boLocMacDinh(): BoLocNhatKy {
  const denNgay = layHomNay();
  const tuNgay = new Date(Date.parse(denNgay) - 6 * 86_400_000).toISOString().slice(0, 10);
  return { nguoi: "", thaoTac: "", tuNgay, denNgay };
}

function kiemTra({ nguoi, tuNgay, denNgay }: BoLocNhatKy): LoiLoc {
  const loi: LoiLoc = {};
  // Không gửi số CCCD: tham số tìm kiếm nằm trên URL.
  if (/^\d{12}$/.test(nguoi)) loi.nguoi = msg("MSG-E002", "Người");
  else if (nguoi.length > 100) loi.nguoi = msg("MSG-E007", "Người", 100);
  if (!tuNgay) loi.tuNgay = msg("MSG-E002", "Từ ngày");
  if (!denNgay) loi.denNgay = msg("MSG-E002", "Đến ngày");
  else if (tuNgay && denNgay < tuNgay) loi.denNgay = msg("MSG-E031");
  return loi;
}

function thongBaoLoi(e: unknown): string {
  if (!(e instanceof ApiError)) return msg("MSG-E999");
  // 403 không có nội dung, màn hình tự chọn thông báo.
  return e.status === 403 ? msg("MSG-E027") : e.message;
}

export default function TrangNhatKy() {
  const user = useRequireAuth();
  if (!user)
    return (
      <p role="status" className="text-sm text-[#475569]">
        Đang tải...
      </p>
    );
  if (user.vaiTro !== "ADMIN") return <Alert>{msg("MSG-E027")}</Alert>;
  // Chỉ dựng khi đã đăng nhập: bộ lọc mặc định đọc ngày hiện tại, không được tính lúc dựng trang sẵn.
  return <NhatKyThaoTac key={user.id} />;
}

function NhatKyThaoTac() {
  const [boLoc, setBoLoc] = useState(boLocMacDinh);
  const [trang, setTrang] = useState(0);
  const [loiLoc, setLoiLoc] = useState<LoiLoc>({});
  const [daTai, setDaTai] = useState<DaTai | null>(null);

  useEffect(() => {
    let daHuy = false;
    layNhatKy(boLoc, trang)
      .then((duLieu) => !daHuy && setDaTai({ boLoc, trang, duLieu, loi: null }))
      .catch((e) => !daHuy && setDaTai({ boLoc, trang, duLieu: null, loi: thongBaoLoi(e) }));
    return () => {
      daHuy = true;
    };
  }, [boLoc, trang]);

  const dangTai = daTai?.boLoc !== boLoc || daTai.trang !== trang;
  const duLieu = dangTai ? null : daTai.duLieu;
  const loi = dangTai ? null : daTai.loi;

  function khiLoc(e: React.FormEvent<HTMLFormElement>) {
    e.preventDefault();
    const daNhap = Object.fromEntries(new FormData(e.currentTarget)) as BoLocNhatKy;
    const moi = { ...daNhap, nguoi: daNhap.nguoi.trim() };
    const loiMoi = kiemTra(moi);
    setLoiLoc(loiMoi);
    if (Object.keys(loiMoi).length > 0) return;
    setBoLoc(moi);
    setTrang(0);
  }

  const loiO = (ten: keyof LoiLoc) =>
    loiLoc[ten] && (
      <span className="mt-1 block text-xs text-[#991B1B]" data-testid={`${ten}-error`}>
        {loiLoc[ten]}
      </span>
    );

  return (
    <section className="space-y-4">
      <div className="gov-sheet border-t-[3px] border-t-[#16325C] px-5 py-4">
        <h1 className="font-official text-2xl font-bold text-[#172030]">Nhật ký thao tác</h1>
        {duLieu && (
          <p className="mt-0.5 text-xs text-[#475569]">
            Tổng số: <span className="tabular-nums font-semibold text-[#172030]">{duLieu.tongSo}</span> dòng
          </p>
        )}
      </div>

      <form
        role="search"
        noValidate
        onSubmit={khiLoc}
        className="gov-sheet grid items-start gap-4 p-4 text-sm md:grid-cols-[2fr_2fr_1fr_1fr_auto]"
      >
        <label className="font-semibold text-[#172030]">
          Người
          <input name="nguoi" type="search" placeholder="Họ tên hoặc tên đăng nhập cán bộ" className={O_NHAP} />
          {loiO("nguoi")}
        </label>
        <label className="font-semibold text-[#172030]">
          Loại thao tác
          <select name="thaoTac" className={O_NHAP}>
            <option value="">Tất cả</option>
            {Object.entries(NHAN_THAO_TAC).map(([ma, nhan]) => (
              <option key={ma} value={ma}>
                {nhan}
              </option>
            ))}
          </select>
        </label>
        <label className="font-semibold text-[#172030]">
          Từ ngày
          <input name="tuNgay" type="date" defaultValue={boLoc.tuNgay} className={O_NHAP} />
          {loiO("tuNgay")}
        </label>
        <label className="font-semibold text-[#172030]">
          Đến ngày
          <input name="denNgay" type="date" defaultValue={boLoc.denNgay} className={O_NHAP} />
          {loiO("denNgay")}
        </label>
        <div className="self-end">
          <Button type="submit">Lọc</Button>
        </div>
      </form>

      {loi && <Alert>{loi}</Alert>}
      {dangTai && (
        <p role="status" className="gov-sheet p-5 text-sm text-[#475569]">
          Đang tải...
        </p>
      )}
      {duLieu && duLieu.danhSach.length === 0 && (
        <p className="gov-sheet p-5 text-sm text-[#475569]">Không có nhật ký nào trong khoảng đã chọn.</p>
      )}
      {duLieu && duLieu.danhSach.length > 0 && (
        <div className="gov-sheet overflow-x-auto">
          <table
            className="w-full text-sm [&_td]:px-4 [&_td]:py-2.5 [&_th]:px-4 [&_th]:py-2.5"
            data-testid="audit-table"
          >
            <thead className="border-b border-[#D8E0EA] bg-[#F1F5F9] text-left text-xs font-bold uppercase tracking-wide text-[#475569]">
              <tr>
                <th>Thời điểm</th>
                <th>Người thực hiện</th>
                <th>Thao tác</th>
                <th>Đối tượng</th>
                <th>Chi tiết</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-[#D8E0EA]">
              {duLieu.danhSach.map((d) => (
                <tr key={d.id} data-testid="audit-row">
                  <td className="tabular-nums whitespace-nowrap">{formatDateTimeSeconds(d.thoiDiem)}</td>
                  <td>{d.tenNguoiThucHien ?? "—"}</td>
                  <td className="font-medium">{NHAN_THAO_TAC[d.thaoTac] ?? d.thaoTac}</td>
                  <td>{d.tenDoiTuong ?? "—"}</td>
                  <td>{nhanChiTiet(d)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      {duLieu && <Pager page={trang} totalPages={duLieu.tongSoTrang} onChange={setTrang} />}
    </section>
  );
}
