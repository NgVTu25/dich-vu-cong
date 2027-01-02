/* Danh sách hồ sơ của người đang đăng nhập (SCR-CIT-004). */
"use client";

import Link from "next/link";
import { useEffect, useState } from "react";
import { useRequireAuth } from "@/components/AuthProvider";
import { NhanTrangThai } from "@/components/NhanTrangThai";
import { Alert, Button, Field, SelectField } from "@/components/ui";
import { api, ApiError } from "@/lib/api";
import { formatDate, formatDateTime } from "@/lib/format";
import { layDanhSachHoSo, NHAN_TRANG_THAI_HO_SO, xoaHoSoNhap } from "@/lib/ho-so";
import { msg } from "@/lib/messages";
import type { HoSoTomTat, KetQuaTrang, ThuTucTomTat } from "@/lib/types";

export default function TrangHoSoCuaToi() {
  const user = useRequireAuth();
  if (!user)
    return (
      <p role="status" className="text-sm text-[#57534E]">
        Đang tải...
      </p>
    );
  // key: người khác đăng nhập thì bộ lọc trở về mặc định.
  return <DanhSachHoSo key={user.id} />;
}

function DanhSachHoSo() {
  const [thuTuc, setThuTuc] = useState<ThuTucTomTat[]>([]);
  const [loc, setLoc] = useState("");
  const [trang, setTrang] = useState(0);
  const [duLieu, setDuLieu] = useState<KetQuaTrang<HoSoTomTat> | null>(null);
  const [loi, setLoi] = useState<string | null>(null);
  const [lanTai, setLanTai] = useState(0);
  const [dangXoa, setDangXoa] = useState(false);

  useEffect(() => {
    // Lỗi thì chỉ thiếu lựa chọn lọc theo thủ tục, danh sách hồ sơ vẫn dùng được.
    api<ThuTucTomTat[]>("/api/thu-tuc")
      .then(setThuTuc)
      .catch(() => {});
  }, []);

  useEffect(() => {
    let daHuy = false;
    layDanhSachHoSo(loc, trang)
      .then((ketQua) => !daHuy && setDuLieu(ketQua))
      .catch((e) => !daHuy && setLoi(e instanceof ApiError ? e.message : msg("MSG-E999")));
    return () => {
      daHuy = true;
      // Next.js giữ trang đã rời ở dạng ẩn, nên phải tự xóa để người đăng nhập sau không thấy hồ sơ cũ.
      setDuLieu(null);
      setLoi(null);
    };
  }, [loc, trang, lanTai]);

  function khiLoc(e: React.FormEvent<HTMLFormElement>) {
    e.preventDefault();
    const daNhap = [...new FormData(e.currentTarget)].filter(([, giaTri]) => giaTri) as [string, string][];
    setLoc(new URLSearchParams(daNhap).toString());
    setTrang(0);
  }

  async function xoaNhap(h: HoSoTomTat) {
    if (
      !window.confirm(
        `Xóa hồ sơ nháp "${h.tenThuTuc}" (sửa lần cuối ${formatDateTime(h.ngaySua)})? Tờ khai và tệp đính kèm sẽ mất hẳn.`,
      )
    )
      return;
    setDangXoa(true);
    try {
      await xoaHoSoNhap(h.id);
      // Xóa dòng cuối của trang sau thì lùi một trang, không để trang trống.
      if (trang > 0 && duLieu?.danhSach.length === 1) setTrang(trang - 1);
      else setLanTai(lanTai + 1);
    } catch (e) {
      setLoi(e instanceof ApiError ? e.message : msg("MSG-E999"));
    } finally {
      setDangXoa(false);
    }
  }

  return (
    <section className="space-y-4">
      <h1 className="font-official text-2xl font-bold text-[#7A1111]">Hồ sơ của tôi</h1>
      <form
        role="search"
        onSubmit={khiLoc}
        className="gov-sheet grid items-end gap-4 p-4 md:grid-cols-[1fr_1fr_1fr_auto]"
      >
        <SelectField label="Trạng thái" name="trangThai" onChange={(e) => e.target.form!.requestSubmit()}>
          <option value="">Tất cả</option>
          {Object.entries(NHAN_TRANG_THAI_HO_SO).map(([ma, nhan]) => (
            <option key={ma} value={ma}>
              {nhan}
            </option>
          ))}
        </SelectField>
        <SelectField label="Thủ tục" name="maThuTuc" onChange={(e) => e.target.form!.requestSubmit()}>
          <option value="">Tất cả</option>
          {thuTuc.map((t) => (
            <option key={t.maThuTuc} value={t.maThuTuc}>
              {t.tenThuTuc}
            </option>
          ))}
        </SelectField>
        <Field label="Mã hồ sơ" name="maHoSo" type="search" placeholder="HS-20261223-000001" />
        <Button type="submit">Tìm</Button>
      </form>
      {loi && <Alert>{loi}</Alert>}
      {!duLieu && !loi && (
        <p role="status" className="text-sm text-[#57534E]">
          Đang tải...
        </p>
      )}
      {duLieu?.tongSo === 0 && (
        <p className="gov-sheet p-5 text-sm text-[#57534E]">
          {loc ? "Không có hồ sơ phù hợp." : "Bạn chưa có hồ sơ nào."}
        </p>
      )}
      {duLieu && duLieu.tongSo > 0 && (
        <div className="gov-sheet overflow-x-auto">
          <table
            className="w-full text-sm [&_td]:px-4 [&_td]:py-2.5 [&_th]:px-4 [&_th]:py-2.5"
            data-testid="application-list"
          >
            <thead className="border-b border-[#E2DCD0] bg-[#F5EFE6] text-left text-xs font-bold uppercase text-[#57534E]">
              <tr>
                <th>Mã hồ sơ</th>
                <th>Thủ tục</th>
                <th>Ngày nộp</th>
                <th>Hạn giải quyết</th>
                <th>Trạng thái</th>
                <th>Thao tác</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-[#E2DCD0]">
              {duLieu.danhSach.map((h) => (
                <tr key={h.id}>
                  <td className="tabular-nums whitespace-nowrap">{h.maHoSo ?? "(chưa có)"}</td>
                  <td>
                    {h.tenThuTuc}
                    {/* Nháp chưa có mã và ngày nộp, nên cần mốc này để phân biệt các nháp cùng thủ tục. */}
                    {h.trangThai === "DRAFT" && (
                      <span className="block text-xs text-[#57534E]">Sửa lần cuối {formatDateTime(h.ngaySua)}</span>
                    )}
                  </td>
                  <td className="tabular-nums whitespace-nowrap">{formatDateTime(h.ngayNop)}</td>
                  <td className="tabular-nums whitespace-nowrap">{formatDate(h.hanGiaiQuyet)}</td>
                  <td>
                    <NhanTrangThai trangThai={h.trangThai} />
                  </td>
                  <td className="space-x-3 whitespace-nowrap font-semibold text-[#8B1515] [&_a:hover]:underline">
                    <Link href={`/ho-so/${h.id}`} aria-label={`Xem ${h.maHoSo ?? `nháp ${h.tenThuTuc}`}`}>
                      Xem
                    </Link>
                    {h.trangThai === "DRAFT" && h.choLuuNhap && (
                      <Link href={`/thu-tuc/${encodeURIComponent(h.maThuTuc)}/nop-ho-so`}>Tiếp tục kê khai</Link>
                    )}
                    {h.trangThai === "DRAFT" && (
                      <button
                        type="button"
                        className="font-semibold hover:underline disabled:opacity-60"
                        disabled={dangXoa}
                        aria-label={`Xóa nháp ${h.tenThuTuc}`}
                        onClick={() => xoaNhap(h)}
                      >
                        Xóa
                      </button>
                    )}
                    {h.trangThai === "NEED_SUPPLEMENT" && <Link href={`/ho-so/${h.id}/bo-sung`}>Bổ sung hồ sơ</Link>}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      {duLieu && duLieu.tongSoTrang > 1 && (
        <div className="flex items-center gap-3 text-sm tabular-nums">
          <Button type="button" disabled={trang === 0} onClick={() => setTrang(trang - 1)}>
            Trước
          </Button>
          Trang {trang + 1} / {duLieu.tongSoTrang}
          <Button type="button" disabled={trang + 1 >= duLieu.tongSoTrang} onClick={() => setTrang(trang + 1)}>
            Sau
          </Button>
        </div>
      )}
    </section>
  );
}
