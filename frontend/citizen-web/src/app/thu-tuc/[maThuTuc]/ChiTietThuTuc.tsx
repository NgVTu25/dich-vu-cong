/* Hướng dẫn và thành phần hồ sơ của một thủ tục (SCR-CIT-008). */
"use client";

import Link from "next/link";
import { use, useEffect, useState } from "react";
import { useAuth } from "@/components/AuthProvider";
import { NhanGiayTo } from "@/components/NhanGiayTo";
import { Alert, Button } from "@/components/ui";
import { api, ApiError } from "@/lib/api";
import { msg } from "@/lib/messages";
import type { ThuTucChiTiet } from "@/lib/types";

export function ChiTietThuTuc({ params }: { params: Promise<{ maThuTuc: string }> }) {
  const maThuTuc = decodeURIComponent(use(params).maThuTuc);
  const { user, loading } = useAuth();
  const [thuTuc, setThuTuc] = useState<ThuTucChiTiet | null>(null);
  const [loi, setLoi] = useState<{ noiDung: string; thuLai: boolean } | null>(null);
  const [lanTai, setLanTai] = useState(0);

  useEffect(() => {
    if (loading) return;
    let daHuy = false;
    api<ThuTucChiTiet>(`/api/thu-tuc/${encodeURIComponent(maThuTuc)}`)
      .then((ketQua) => !daHuy && setThuTuc(ketQua))
      .catch((e) => {
        if (daHuy) return;
        const khongTonTai = e instanceof ApiError && e.status === 404;
        setLoi({ noiDung: khongTonTai ? e.message : msg("MSG-E999"), thuLai: !khongTonTai });
      });
    return () => {
      daHuy = true;
      // Next.js giữ trang đã rời ở dạng ẩn, nên phải tự xóa lỗi của lần xem trước.
      setLoi(null);
    };
  }, [loading, maThuTuc, lanTai]);

  const thongTin: [string, string | null][] = thuTuc
    ? [
        ["Mã quốc gia", thuTuc.maQuocGia ?? "Chưa có"],
        ["Lĩnh vực", thuTuc.linhVuc],
        ["Cơ quan giải quyết", thuTuc.coQuanGiaiQuyet],
        ["Thời hạn giải quyết", `${thuTuc.soNgayXuLy} ngày làm việc`],
        ["Lệ phí", thuTuc.lePhi],
        ["Căn cứ pháp lý", thuTuc.canCuPhapLy],
        ["Mô tả", thuTuc.moTa],
      ]
    : [];

  return (
    <article className="space-y-5">
      <Link href="/" className="inline-block text-sm font-medium text-[#8B1515] hover:underline">
        ← Danh mục thủ tục
      </Link>
      {loi && (
        <div className="space-y-3">
          <Alert>{loi.noiDung}</Alert>
          {loi.thuLai && (
            <Button type="button" onClick={() => setLanTai(lanTai + 1)}>
              Thử lại
            </Button>
          )}
        </div>
      )}
      {!thuTuc && !loi && (
        <p role="status" className="text-sm text-[#57534E]">
          Đang tải...
        </p>
      )}
      {thuTuc && (
        <>
          <div className="gov-sheet border-t-[3px] border-t-[#A61C1C] p-5 sm:p-6">
            <h1 className="font-official text-2xl font-bold text-[#1C1917] sm:text-3xl">{thuTuc.tenThuTuc}</h1>
            <dl className="mt-4 grid gap-x-6 gap-y-2.5 border-t border-[#E2DCD0] pt-4 text-sm md:grid-cols-[190px_1fr]">
              {thongTin
                .filter(([, giaTri]) => giaTri)
                .map(([nhan, giaTri]) => (
                  <div key={nhan} className="contents">
                    <dt className="font-semibold text-[#57534E]">{nhan}</dt>
                    <dd>{giaTri}</dd>
                  </div>
                ))}
            </dl>
          </div>
          <section className="gov-sheet p-5">
            <h2 className="mb-3 text-base font-bold text-[#7A1111]">Thành phần hồ sơ</h2>
            {thuTuc.giayToYeuCau.length === 0 ? (
              <p className="text-sm text-[#57534E]">Thủ tục này không yêu cầu giấy tờ đính kèm.</p>
            ) : (
              <ul className="list-disc space-y-1.5 pl-5 text-sm" data-testid="required-docs">
                {thuTuc.giayToYeuCau.map((g) => (
                  <li key={g.maGiayTo}>
                    {g.tenGiayTo} <NhanGiayTo giayTo={g} />
                  </li>
                ))}
              </ul>
            )}
          </section>
          {user ? (
            <Link
              href={`/thu-tuc/${encodeURIComponent(maThuTuc)}/nop-ho-so`}
              data-testid="start-submit"
              className="inline-block rounded border border-[#8B1515] bg-[#A61C1C] px-5 py-2.5 text-sm font-semibold text-white hover:bg-[#851414]"
            >
              Nộp hồ sơ trực tuyến
            </Link>
          ) : (
            <p className="gov-sheet p-5 text-sm">
              Vui lòng{" "}
              <Link href="/dang-nhap" className="font-semibold text-[#A61C1C] underline">
                đăng nhập
              </Link>{" "}
              để nộp hồ sơ trực tuyến.
            </p>
          )}
        </>
      )}
    </article>
  );
}
