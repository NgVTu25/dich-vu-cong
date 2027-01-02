/* Trang danh sách hồ sơ người dân đã nộp, lọc theo trạng thái, thủ tục, từ khóa (SCR-OFF-001). */
"use client";

import Link from "next/link";
import { useEffect, useState } from "react";
import { useRequireAuth } from "@/components/AuthProvider";
import { NhanTrangThai } from "@/components/NhanTrangThai";
import { Pager } from "@/components/Pager";
import { Alert, Button, Notice } from "@/components/ui";
import { ApiError } from "@/lib/api";
import { formatDate, formatDateTime, layHomNay } from "@/lib/format";
import { layDanhSachHoSo, NHAN_TRANG_THAI_HO_SO, TEN_THU_TUC, tiepNhanHoSo } from "@/lib/ho-so";
import { msg } from "@/lib/messages";
import type { HoSoTomTat, KetQuaTrang, TrangThaiHoSo } from "@/lib/types";

const BO_LOC: (TrangThaiHoSo | "ALL")[] = ["ALL", "SUBMITTED", "IN_REVIEW", "NEED_SUPPLEMENT", "APPROVED", "REJECTED"];
const layThongBaoLoi = (e: unknown) => (e instanceof ApiError ? e.message : msg("MSG-E999"));
const DA_KET_THUC: TrangThaiHoSo[] = ["APPROVED", "REJECTED"];

const laQuaHan = (h: HoSoTomTat) =>
  !!h.hanGiaiQuyet && h.hanGiaiQuyet < layHomNay() && !DA_KET_THUC.includes(h.trangThai);

const O_LOC =
  "rounded border border-[#CBD5E1] bg-white px-2.5 py-1.5 text-sm outline-none focus:border-[#16325C] focus:ring-2 focus:ring-[#16325C]/20";

export default function TrangHoSo() {
  const user = useRequireAuth();
  if (!user)
    return (
      <p role="status" className="text-sm text-[#475569]">
        Đang tải...
      </p>
    );
  // key: người khác đăng nhập thì bộ lọc trở về mặc định.
  return <DanhSachHoSo key={user.id} />;
}

function DanhSachHoSo() {
  const [loc, setLoc] = useState("trangThai=SUBMITTED");
  const [trang, setTrang] = useState(0);
  const [ketQua, setKetQua] = useState<{ khoa: string; duLieu?: KetQuaTrang<HoSoTomTat>; loi?: string } | null>(null);
  const [lanTai, setLanTai] = useState(0);
  const [thaoTac, setThaoTac] = useState<{ thongBao?: string; loi?: string }>({});
  const [dangGui, setDangGui] = useState(false);
  const khoa = `${loc}:${trang}:${lanTai}`;

  useEffect(() => {
    let daHuy = false;
    layDanhSachHoSo(loc, trang)
      .then((duLieu) => {
        if (daHuy) return;
        // Trang cuối vừa hết hồ sơ sau khi tiếp nhận thì lùi về trang còn dữ liệu.
        if (trang > 0 && duLieu.danhSach.length === 0) setTrang(trang - 1);
        else setKetQua({ khoa, duLieu });
      })
      .catch((e) => !daHuy && setKetQua({ khoa, loi: layThongBaoLoi(e) }));
    return () => {
      daHuy = true;
    };
  }, [loc, trang, khoa]);

  // Next.js giữ trang đã rời ở dạng ẩn, nên phải tự xóa thông báo cũ.
  useEffect(() => () => setThaoTac({}), []);

  function khiLoc(e: React.FormEvent<HTMLFormElement>) {
    e.preventDefault();
    setLoc(new URLSearchParams(Object.fromEntries(new FormData(e.currentTarget)) as Record<string, string>).toString());
    setTrang(0);
    setThaoTac({});
  }

  async function khiTiepNhan(id: string) {
    setThaoTac({});
    setDangGui(true);
    try {
      if (!(await tiepNhanHoSo(id))) return;
      setThaoTac({ thongBao: msg("MSG-I008") });
      setLanTai((n) => n + 1);
    } catch (e) {
      setThaoTac({ loi: layThongBaoLoi(e) });
      if (e instanceof ApiError && e.status === 409) setLanTai((n) => n + 1);
    } finally {
      setDangGui(false);
    }
  }

  const { duLieu, loi } = ketQua?.khoa === khoa ? ketQua : {};
  return (
    <section className="space-y-4">
      <div className="gov-sheet flex flex-wrap items-end justify-between gap-3 border-t-[3px] border-t-[#16325C] px-5 py-4">
        <div>
          <h1 className="font-official text-2xl font-bold text-[#172030]">Hồ sơ</h1>
          {duLieu && (
            <p className="mt-0.5 text-xs text-[#475569]">
              Tổng số: <b className="tabular-nums">{duLieu.tongSo}</b> hồ sơ
            </p>
          )}
        </div>
        <form
          role="search"
          onSubmit={khiLoc}
          className="flex flex-wrap items-center gap-3 text-sm [&_span]:mr-2 [&_span]:font-semibold"
        >
          <label>
            <span>Trạng thái</span>
            <select
              name="trangThai"
              data-testid="status-filter"
              className={O_LOC}
              defaultValue="SUBMITTED"
              onChange={(e) => e.target.form!.requestSubmit()}
            >
              {BO_LOC.map((t) => (
                <option key={t} value={t}>
                  {t === "ALL" ? "Tất cả" : NHAN_TRANG_THAI_HO_SO[t]}
                </option>
              ))}
            </select>
          </label>
          <label>
            <span>Thủ tục</span>
            <select name="maThuTuc" className={O_LOC} onChange={(e) => e.target.form!.requestSubmit()}>
              <option value="">Tất cả</option>
              {Object.entries(TEN_THU_TUC).map(([ma, ten]) => (
                <option key={ma} value={ma}>
                  {ten}
                </option>
              ))}
            </select>
          </label>
          <input
            name="tuKhoa"
            type="search"
            aria-label="Tìm hồ sơ"
            placeholder="Mã hồ sơ, CCCD, họ tên"
            className={O_LOC}
          />
          <Button type="submit">Tìm</Button>
        </form>
      </div>

      {thaoTac.thongBao && <Notice>{thaoTac.thongBao}</Notice>}
      {thaoTac.loi && <Alert>{thaoTac.loi}</Alert>}
      {loi && <Alert>{loi}</Alert>}
      {!duLieu && !loi && (
        <p role="status" className="gov-sheet p-5 text-sm text-[#475569]">
          Đang tải...
        </p>
      )}
      {duLieu?.danhSach.length === 0 && <p className="gov-sheet p-5 text-sm text-[#475569]">Không có hồ sơ.</p>}
      {duLieu && duLieu.danhSach.length > 0 && (
        <div className="gov-sheet overflow-x-auto">
          <table
            className="w-full text-sm [&_td]:px-4 [&_td]:py-2.5 [&_th]:px-4 [&_th]:py-2.5"
            data-testid="application-table"
          >
            <thead className="border-b border-[#D8E0EA] bg-[#F1F5F9] text-left text-xs font-bold uppercase tracking-wide text-[#475569]">
              <tr>
                <th>Mã hồ sơ</th>
                <th>Thủ tục</th>
                <th>Người nộp</th>
                <th>Ngày nộp</th>
                <th>Hạn giải quyết</th>
                <th>Trạng thái</th>
                <th>Tiếp nhận / Thao tác</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-[#D8E0EA]">
              {duLieu.danhSach.map((h) => (
                <tr key={h.id} data-testid="application-row" className="hover:bg-[#F8FAFC]">
                  <td className="font-mono tabular-nums whitespace-nowrap">
                    <Link href={`/ho-so/${h.id}`} className="font-semibold text-[#16325C] hover:underline">
                      {h.maHoSo}
                    </Link>
                  </td>
                  <td>{h.tenThuTuc}</td>
                  <td>
                    <div className="font-medium">{h.hoTenNguoiNop}</div>
                    <div className="text-xs tabular-nums text-[#475569]">{h.soCccdNguoiNop}</div>
                  </td>
                  <td className="tabular-nums whitespace-nowrap">{formatDateTime(h.ngayNop)}</td>
                  <td className={`tabular-nums whitespace-nowrap ${laQuaHan(h) ? "font-semibold text-[#B91C1C]" : ""}`}>
                    {formatDate(h.hanGiaiQuyet)}
                    {laQuaHan(h) && " (quá hạn)"}
                  </td>
                  <td>
                    <NhanTrangThai trangThai={h.trangThai} />
                  </td>
                  <td className="whitespace-nowrap">
                    <div>{h.trangThai === "SUBMITTED" ? "Chưa tiếp nhận" : "Đã tiếp nhận"}</div>
                    {h.tenCanBoXuLy && <div className="text-xs text-[#475569]">{h.tenCanBoXuLy}</div>}
                    <div className="mt-1.5 flex items-center gap-3">
                      {h.trangThai === "SUBMITTED" && (
                        <Button
                          type="button"
                          className="px-2.5 py-1 text-xs"
                          disabled={dangGui}
                          onClick={() => khiTiepNhan(h.id)}
                        >
                          Tiếp nhận
                        </Button>
                      )}
                      <Link href={`/ho-so/${h.id}`} className="font-semibold text-[#16325C] hover:underline">
                        {h.trangThai === "IN_REVIEW" ? "Xử lý" : "Xem"}
                      </Link>
                    </div>
                  </td>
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
