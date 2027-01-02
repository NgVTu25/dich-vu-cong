/* Thông tin chung, tờ khai chỉ đọc, giấy tờ đính kèm và lịch sử của một hồ sơ (SCR-CIT-005). */
"use client";

import Link from "next/link";
import { use, useEffect, useState } from "react";
import { useRequireAuth } from "@/components/AuthProvider";
import { BieuMauLazy } from "@/components/BieuMauLazy";
import { DanhSachGiayTo } from "@/components/DanhSachGiayTo";
import { NhanTrangThai } from "@/components/NhanTrangThai";
import { Alert } from "@/components/ui";
import { YeuCauBoSung } from "@/components/YeuCauBoSung";
import { ApiError } from "@/lib/api";
import { formatDate, formatDateTime } from "@/lib/format";
import { layHoSo, NHAN_THAO_TAC, NHAN_TRANG_THAI_HO_SO, taiTepVe } from "@/lib/ho-so";
import { msg } from "@/lib/messages";
import type { HoSoChiTiet } from "@/lib/types";

const layThongBaoLoi = (e: unknown) => (e instanceof ApiError ? e.message : msg("MSG-E999"));

export function ChiTietHoSo({ params }: { params: Promise<{ id: string }> }) {
  const { id } = use(params);
  const user = useRequireAuth();
  const [hoSo, setHoSo] = useState<HoSoChiTiet | null>(null);
  const [loi, setLoi] = useState<string | null>(null);

  useEffect(() => {
    if (!user) return;
    let daHuy = false;
    layHoSo(id)
      .then((ketQua) => !daHuy && setHoSo(ketQua))
      .catch((e) => !daHuy && setLoi(layThongBaoLoi(e)));
    return () => {
      daHuy = true;
      // Next.js giữ trang đã rời ở dạng ẩn, nên phải tự xóa để người đăng nhập sau không thấy hồ sơ cũ.
      setHoSo(null);
      setLoi(null);
    };
  }, [user, id]);

  const tieuDe = "mb-3 text-base font-bold text-[#7A1111]";
  return (
    <article className="space-y-5">
      <Link href="/ho-so" className="inline-block text-sm font-medium text-[#8B1515] hover:underline">
        ← Hồ sơ của tôi
      </Link>
      {!hoSo && !loi && (
        <p role="status" className="text-sm text-[#57534E]">
          Đang tải...
        </p>
      )}
      {hoSo && (
        <>
          <div className="gov-sheet border-t-[3px] border-t-[#A61C1C] p-5">
            <h1 className="font-official text-2xl font-bold">{hoSo.tenThuTuc}</h1>
            <dl
              data-testid="application-info"
              className="mt-4 grid gap-x-6 gap-y-2 border-t border-[#E2DCD0] pt-4 text-sm md:grid-cols-[180px_1fr] [&_dt]:font-semibold [&_dt]:text-[#57534E]"
            >
              <dt>Mã hồ sơ</dt>
              <dd className="tabular-nums">{hoSo.maHoSo ?? "(chưa có)"}</dd>
              <dt>Trạng thái</dt>
              <dd>
                <NhanTrangThai trangThai={hoSo.trangThai} />
              </dd>
              <dt>Ngày nộp</dt>
              <dd className="tabular-nums">{formatDateTime(hoSo.ngayNop)}</dd>
              <dt>Hạn giải quyết</dt>
              <dd className="tabular-nums">{formatDate(hoSo.hanGiaiQuyet)}</dd>
            </dl>
            {hoSo.trangThai === "DRAFT" && hoSo.choLuuNhap && (
              <Link
                href={`/thu-tuc/${encodeURIComponent(hoSo.maThuTuc)}/nop-ho-so`}
                className="mt-4 inline-block text-sm font-semibold text-[#8B1515] hover:underline"
              >
                Tiếp tục kê khai
              </Link>
            )}
          </div>

          {hoSo.trangThai === "NEED_SUPPLEMENT" && (
            <YeuCauBoSung hoSo={hoSo}>
              <Link href={`/ho-so/${id}/bo-sung`} className="inline-block font-semibold text-[#8B1515] underline">
                Bổ sung hồ sơ
              </Link>
            </YeuCauBoSung>
          )}

          <section className="gov-sheet overflow-x-auto p-5">
            <h2 className={tieuDe}>Lịch sử xử lý</h2>
            <table
              className="w-full text-sm [&_td]:py-2 [&_td]:pr-4 [&_th]:py-2 [&_th]:pr-4"
              data-testid="application-history"
            >
              <thead className="border-b border-[#E2DCD0] text-left text-xs font-bold uppercase text-[#57534E]">
                <tr>
                  <th>Thời gian</th>
                  <th>Thao tác</th>
                  <th>Người thực hiện</th>
                  <th>Trạng thái</th>
                  <th>Ghi chú</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-[#E2DCD0]">
                {hoSo.lichSu.map((s, i) => (
                  <tr key={i}>
                    <td className="tabular-nums whitespace-nowrap">{formatDateTime(s.ngayTao)}</td>
                    <td>{NHAN_THAO_TAC[s.thaoTac] ?? s.thaoTac}</td>
                    <td>{s.tenNguoiThucHien}</td>
                    <td>{NHAN_TRANG_THAI_HO_SO[s.trangThaiSau]}</td>
                    <td className="whitespace-pre-wrap">{s.ghiChu}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </section>

          <section className="gov-sheet p-5">
            <h2 className={tieuDe}>Tờ khai</h2>
            <BieuMauLazy bieuMau={hoSo.bieuMau} duLieuBanDau={hoSo.duLieuToKhai} chiDoc />
          </section>

          <section>
            <h2 className={tieuDe}>Thành phần hồ sơ</h2>
            <DanhSachGiayTo
              giayToYeuCau={hoSo.giayToYeuCau}
              tepDinhKem={hoSo.tepDinhKem}
              idHoSo={id}
              onTaiVe={(tep) => {
                setLoi(null);
                taiTepVe(id, tep).catch((e) => setLoi(layThongBaoLoi(e)));
              }}
            />
          </section>
        </>
      )}
      {loi && <Alert>{loi}</Alert>}
    </article>
  );
}
