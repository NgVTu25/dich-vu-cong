/* Số hồ sơ theo thủ tục và trạng thái (SCR-OFF-011), chỉ ADMIN. */
"use client";

import { useRouter } from "next/navigation";
import { useCallback, useEffect, useState } from "react";
import { useAuth } from "@/components/AuthProvider";
import { ChiAdmin } from "@/components/ChiAdmin";
import { Alert, Button } from "@/components/ui";
import { thongBaoLoi } from "@/lib/bieu-mau";
import { api } from "@/lib/api";
import { NHAN_TRANG_THAI_HO_SO } from "@/lib/ho-so";

type ThongKeThuTuc = {
  maThuTuc: string;
  tenThuTuc: string;
  theoTrangThai: Record<string, number>;
  tongSo: number;
};

const COT = Object.entries(NHAN_TRANG_THAI_HO_SO);

export default function TrangThongKe() {
  const { user, loading } = useAuth();
  const router = useRouter();
  useEffect(() => {
    if (!loading && !user) router.replace("/dang-nhap");
  }, [loading, user, router]);
  if (!user)
    return (
      <p role="status" className="text-sm text-[#475569]">
        Đang tải...
      </p>
    );
  return (
    <ChiAdmin>
      <BangThongKe />
    </ChiAdmin>
  );
}

function BangThongKe() {
  const [danhSach, setDanhSach] = useState<ThongKeThuTuc[] | null>(null);
  const [loi, setLoi] = useState<string | null>(null);
  const [dangTai, setDangTai] = useState(true);

  const tai = useCallback(
    () =>
      api<{ danhSach: ThongKeThuTuc[] }>("/api/thong-ke/ho-so")
        .then(
          (kq) => {
            setDanhSach(kq.danhSach);
            setLoi(null);
          },
          (e) => {
            setDanhSach(null);
            setLoi(thongBaoLoi(e));
          },
        )
        .finally(() => setDangTai(false)),
    [],
  );

  useEffect(() => {
    void tai();
  }, [tai]);

  const tong = (lay: (t: ThongKeThuTuc) => number) => (danhSach ?? []).reduce((s, t) => s + lay(t), 0);

  return (
    <section className="space-y-4">
      <div className="gov-sheet flex flex-wrap items-center justify-between gap-3 border-t-[3px] border-t-[#16325C] px-5 py-4">
        <h1 className="font-official text-2xl font-bold text-[#172030]">Thống kê hồ sơ</h1>
        <Button
          type="button"
          disabled={dangTai}
          onClick={() => {
            setDangTai(true);
            void tai();
          }}
        >
          Tải lại
        </Button>
      </div>
      {loi && <Alert>{loi}</Alert>}
      {dangTai && (
        <p role="status" className="gov-sheet p-5 text-sm">
          Đang tải...
        </p>
      )}
      {!dangTai && danhSach && (
        <div className="gov-sheet overflow-x-auto">
          <table className="w-full text-sm" data-testid="bang-thong-ke">
            <thead className="border-b border-[#D8E0EA] bg-[#F1F5F9] text-xs font-bold uppercase text-[#475569]">
              <tr>
                <th className="px-4 py-2.5 text-left">Thủ tục</th>
                {COT.map(([ma, nhan]) => (
                  <th key={ma} className="px-3 py-2.5 text-right">
                    {nhan}
                  </th>
                ))}
                <th className="px-4 py-2.5 text-right">Tổng</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-[#D8E0EA] tabular-nums">
              {danhSach.map((t) => (
                <tr key={t.maThuTuc} data-testid="dong-thu-tuc">
                  <td className="px-4 py-2.5 font-medium">{t.tenThuTuc}</td>
                  {COT.map(([ma]) => (
                    <td key={ma} className="px-3 py-2.5 text-right">
                      {t.theoTrangThai[ma] ?? 0}
                    </td>
                  ))}
                  <td className="px-4 py-2.5 text-right font-semibold">{t.tongSo}</td>
                </tr>
              ))}
              <tr className="bg-[#F8FAFC] font-bold" data-testid="dong-tong">
                <td className="px-4 py-2.5">Tổng cộng</td>
                {COT.map(([ma]) => (
                  <td key={ma} className="px-3 py-2.5 text-right">
                    {tong((t) => t.theoTrangThai[ma] ?? 0)}
                  </td>
                ))}
                <td className="px-4 py-2.5 text-right">{tong((t) => t.tongSo)}</td>
              </tr>
            </tbody>
          </table>
        </div>
      )}
    </section>
  );
}
