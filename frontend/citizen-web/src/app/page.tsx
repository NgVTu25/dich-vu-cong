/* Trang chủ: danh mục thủ tục hành chính, xem được khi chưa đăng nhập (SCR-CIT-007). */
"use client";

import Link from "next/link";
import { useEffect, useState } from "react";
import { useAuth } from "@/components/AuthProvider";
import { Alert, Button } from "@/components/ui";
import { api } from "@/lib/api";
import { msg } from "@/lib/messages";
import type { ThuTucTomTat } from "@/lib/types";

function moTaGiayTo({ giayToYeuCau }: ThuTucTomTat) {
  if (giayToYeuCau.length === 0) return "Không yêu cầu giấy tờ đính kèm";
  return `${giayToYeuCau.length} loại giấy tờ, ${giayToYeuCau.filter((g) => g.batBuoc).length} bắt buộc`;
}

export default function TrangChu() {
  const { loading } = useAuth();
  const [danhSach, setDanhSach] = useState<ThuTucTomTat[] | null>(null);
  const [loi, setLoi] = useState(false);

  useEffect(() => {
    // Chờ khôi phục phiên: token hết hạn làm cả API công khai trả 401.
    if (loading || loi) return;
    let daHuy = false;
    api<ThuTucTomTat[]>("/api/thu-tuc")
      .then((ketQua) => !daHuy && setDanhSach(ketQua))
      .catch(() => !daHuy && setLoi(true));
    return () => {
      daHuy = true;
    };
  }, [loading, loi]);

  return (
    <div className="space-y-5">
      <h1 className="font-official text-2xl font-bold text-[#7A1111] sm:text-3xl">Danh mục thủ tục hành chính</h1>
      {loi ? (
        <div className="space-y-3">
          <Alert>{msg("MSG-E009", "thủ tục")}</Alert>
          <Button type="button" onClick={() => setLoi(false)}>
            Thử lại
          </Button>
        </div>
      ) : !danhSach ? (
        <p role="status" className="text-sm text-[#57534E]">
          Đang tải danh mục thủ tục...
        </p>
      ) : danhSach.length === 0 ? (
        <p className="gov-sheet p-5 text-sm text-[#57534E]">Hiện chưa có thủ tục nào đang áp dụng.</p>
      ) : (
        <ul className="grid gap-4 md:grid-cols-2" data-testid="procedure-list">
          {danhSach.map((t) => (
            <li key={t.maThuTuc} className="gov-sheet flex flex-col border-t-[3px] border-t-[#A61C1C] p-5">
              <h2 className="text-lg font-bold leading-snug text-[#1C1917]">{t.tenThuTuc}</h2>
              <dl className="mb-5 mt-3 space-y-2 border-t border-[#E2DCD0] pt-3 text-sm [&_dt]:text-xs [&_dt]:text-[#57534E]">
                <div>
                  <dt>Lĩnh vực</dt>
                  <dd>{t.linhVuc}</dd>
                </div>
                <div>
                  <dt>Mã quốc gia</dt>
                  <dd className="tabular-nums">{t.maQuocGia ?? "Chưa có"}</dd>
                </div>
                <div>
                  <dt>Cơ quan giải quyết</dt>
                  <dd>{t.coQuanGiaiQuyet}</dd>
                </div>
                <div>
                  <dt>Thời hạn giải quyết</dt>
                  <dd>{t.soNgayXuLy} ngày làm việc</dd>
                </div>
                {t.lePhi && (
                  <div>
                    <dt>Lệ phí</dt>
                    <dd>{t.lePhi}</dd>
                  </div>
                )}
                <div>
                  <dt>Thành phần hồ sơ</dt>
                  <dd>{moTaGiayTo(t)}</dd>
                </div>
              </dl>
              <Link
                href={`/thu-tuc/${encodeURIComponent(t.maThuTuc)}`}
                aria-label={`Xem chi tiết ${t.tenThuTuc}`}
                className="mt-auto rounded border border-[#A61C1C] px-3.5 py-2 text-center text-sm font-semibold text-[#8B1515] hover:bg-[#A61C1C] hover:text-white"
              >
                Xem chi tiết
              </Link>
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}
