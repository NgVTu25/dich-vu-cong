/* Danh sách hồ sơ của người đang đăng nhập (SCR-CIT-004). */
"use client";

import Link from "next/link";
import { useEffect, useState } from "react";
import { useRequireAuth } from "@/components/AuthProvider";
import { NhanTrangThai } from "@/components/NhanTrangThai";
import { Alert, Button } from "@/components/ui";
import { ApiError } from "@/lib/api";
import { formatDate, formatDateTime } from "@/lib/format";
import { layDanhSachHoSo } from "@/lib/ho-so";
import { msg } from "@/lib/messages";
import type { HoSoTomTat, KetQuaTrang } from "@/lib/types";

export default function TrangHoSoCuaToi() {
  const user = useRequireAuth();
  const [trang, setTrang] = useState(0);
  const [duLieu, setDuLieu] = useState<KetQuaTrang<HoSoTomTat> | null>(null);
  const [loi, setLoi] = useState<string | null>(null);

  useEffect(() => {
    if (!user) return;
    let daHuy = false;
    layDanhSachHoSo(trang)
      .then((ketQua) => !daHuy && setDuLieu(ketQua))
      .catch((e) => !daHuy && setLoi(e instanceof ApiError ? e.message : msg("MSG-E999")));
    return () => {
      daHuy = true;
      // Next.js giữ trang đã rời ở dạng ẩn, nên phải tự xóa để người đăng nhập sau không thấy hồ sơ cũ.
      setDuLieu(null);
      setLoi(null);
    };
  }, [user, trang]);

  return (
    <section className="space-y-4">
      <h1 className="font-official text-2xl font-bold text-[#7A1111]">Hồ sơ của tôi</h1>
      {loi && <Alert>{loi}</Alert>}
      {!duLieu && !loi && <p role="status" className="text-sm text-[#57534E]">Đang tải...</p>}
      {duLieu?.tongSo === 0 && <p className="gov-sheet p-5 text-sm text-[#57534E]">Bạn chưa có hồ sơ nào.</p>}
      {duLieu && duLieu.tongSo > 0 && (
        <div className="gov-sheet overflow-x-auto">
          <table className="w-full text-sm [&_td]:px-4 [&_td]:py-2.5 [&_th]:px-4 [&_th]:py-2.5" data-testid="application-list">
            <thead className="border-b border-[#E2DCD0] bg-[#F5EFE6] text-left text-xs font-bold uppercase text-[#57534E]">
              <tr><th>Mã hồ sơ</th><th>Thủ tục</th><th>Ngày nộp</th><th>Hạn giải quyết</th><th>Trạng thái</th><th>Thao tác</th></tr>
            </thead>
            <tbody className="divide-y divide-[#E2DCD0]">
              {duLieu.danhSach.map((h) => (
                <tr key={h.id}>
                  <td className="tabular-nums whitespace-nowrap">{h.maHoSo ?? "(chưa có)"}</td>
                  <td>{h.tenThuTuc}</td>
                  <td className="tabular-nums whitespace-nowrap">{formatDateTime(h.ngayNop)}</td>
                  <td className="tabular-nums whitespace-nowrap">{formatDate(h.hanGiaiQuyet)}</td>
                  <td><NhanTrangThai trangThai={h.trangThai} /></td>
                  <td className="space-x-3 whitespace-nowrap font-semibold text-[#8B1515] [&_a:hover]:underline">
                    <Link href={`/ho-so/${h.id}`} aria-label={`Xem ${h.maHoSo ?? `nháp ${h.tenThuTuc}`}`}>Xem</Link>
                    {h.trangThai === "DRAFT" && (
                      <Link href={`/thu-tuc/${encodeURIComponent(h.maThuTuc)}/nop-ho-so`}>Tiếp tục kê khai</Link>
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
          <Button type="button" disabled={trang === 0} onClick={() => setTrang(trang - 1)}>Trước</Button>
          Trang {trang + 1} / {duLieu.tongSoTrang}
          <Button type="button" disabled={trang + 1 >= duLieu.tongSoTrang} onClick={() => setTrang(trang + 1)}>Sau</Button>
        </div>
      )}
    </section>
  );
}
