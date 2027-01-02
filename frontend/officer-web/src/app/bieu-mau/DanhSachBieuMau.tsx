/* Mỗi thủ tục một bảng phiên bản; xem trước và kích hoạt (SCR-OFF-008). */
"use client";

import Link from "next/link";
import { useRouter, useSearchParams } from "next/navigation";
import { useCallback, useEffect, useState } from "react";
import { ChiAdmin } from "@/components/ChiAdmin";
import { XemTruocBieuMau } from "@/components/XemTruocBieuMau";
import { Alert, Button, Notice } from "@/components/ui";
import { ApiError } from "@/lib/api";
import {
  kichHoatPhienBan,
  layDanhSachBieuMau,
  layPhienBan,
  NHAN_TRANG_THAI_PHIEN_BAN,
  thongBaoLoi,
  xoaBanNhap,
} from "@/lib/bieu-mau";
import { formatDateTime } from "@/lib/format";
import { msg } from "@/lib/messages";
import type { BieuMauJson, ThuTucBieuMau } from "@/lib/types";

export function DanhSachBieuMau() {
  return (
    <ChiAdmin>
      <NoiDung />
    </ChiAdmin>
  );
}

function NoiDung() {
  const router = useRouter();
  const daLuu = useSearchParams().get("daLuu");
  const [danhSach, setDanhSach] = useState<ThuTucBieuMau[] | null>(null);
  const [loiTai, setLoiTai] = useState<string | null>(null);
  const [thongBao, setThongBao] = useState<string | null>(null);
  const [daLuuDaXet, setDaLuuDaXet] = useState<string | null>(null);
  const [loi, setLoi] = useState<string | null>(null);
  const [dangGui, setDangGui] = useState(false);
  const [xemTruoc, setXemTruoc] = useState<BieuMauJson | null>(null);

  // Next giữ state của trang khi chuyển qua lại, nên xét daLuu mỗi lần nó đổi chứ không chỉ lúc dựng trang.
  if (daLuu !== daLuuDaXet) {
    setDaLuuDaXet(daLuu);
    if (daLuu && /^[1-9]\d*$/.test(daLuu)) setThongBao(msg("MSG-I016", daLuu));
  }

  const tai = useCallback(
    () =>
      layDanhSachBieuMau().then(
        (ds) => {
          setDanhSach(ds);
          setLoiTai(null);
        },
        (e) => setLoiTai(thongBaoLoi(e)),
      ),
    [],
  );

  useEffect(() => {
    void tai();
  }, [tai]);

  // Ẩn trang thì Form.io bị hủy mà state còn giữ, nên đóng khung xem trước.
  useEffect(
    () => () => {
      setXemTruoc(null);
      setLoi(null);
    },
    [],
  );

  // Bỏ daLuu khỏi URL để tải lại trang không hiện lại thông báo.
  useEffect(() => {
    if (daLuu) router.replace("/bieu-mau");
  }, [daLuu, router]);

  async function xem(maThuTuc: string, phienBan: number) {
    setLoi(null);
    setThongBao(null);
    try {
      setXemTruoc((await layPhienBan(maThuTuc, phienBan)).bieuMau);
    } catch (e) {
      setLoi(thongBaoLoi(e));
    }
  }

  /** Hỏi xác nhận, gửi, rồi tải lại; 404 và 409 nghĩa là danh sách trên màn hình đã cũ. */
  async function thucHien(cauHoi: string, gui: () => Promise<void>, xong: string) {
    if (!window.confirm(cauHoi)) return;
    setDangGui(true);
    setLoi(null);
    setThongBao(null);
    try {
      await gui();
      setThongBao(xong);
      await tai();
    } catch (e) {
      setLoi(thongBaoLoi(e));
      if (e instanceof ApiError && (e.status === 404 || e.status === 409)) await tai();
    } finally {
      setDangGui(false);
    }
  }

  const kichHoat = (maThuTuc: string, phienBan: number) =>
    thucHien(msg("MSG-W002", phienBan), () => kichHoatPhienBan(maThuTuc, phienBan), msg("MSG-I017", phienBan));

  const xoa = (maThuTuc: string, phienBan: number) =>
    thucHien(msg("MSG-W004", phienBan), () => xoaBanNhap(maThuTuc, phienBan), msg("MSG-I020", phienBan));

  return (
    <section className="space-y-4">
      <div className="gov-sheet border-t-[3px] border-t-[#16325C] px-5 py-4">
        <h1 className="font-official text-2xl font-bold text-[#172030]">Biểu mẫu thủ tục</h1>
      </div>
      {thongBao && <Notice>{thongBao}</Notice>}
      {loi && <Alert>{loi}</Alert>}
      {loiTai && (
        <div className="space-y-2">
          <Alert>{loiTai}</Alert>
          <Button type="button" onClick={tai}>
            Thử lại
          </Button>
        </div>
      )}
      {!danhSach && !loiTai && (
        <p role="status" className="gov-sheet p-5 text-sm">
          Đang tải...
        </p>
      )}
      {xemTruoc && <XemTruocBieuMau bieuMau={xemTruoc} onDong={() => setXemTruoc(null)} />}

      {!xemTruoc &&
        danhSach?.map((thuTuc) => (
          <div key={thuTuc.maThuTuc} className="gov-sheet overflow-x-auto" data-testid="thu-tuc">
            <div className="flex flex-wrap items-center justify-between gap-2 px-4 py-3">
              <h2 className="font-bold text-[#172030]">
                {thuTuc.tenThuTuc} ({thuTuc.maThuTuc})
              </h2>
              <Link
                href={`/bieu-mau/${thuTuc.maThuTuc}/thiet-ke`}
                className="text-sm font-semibold text-[#16325C] underline"
              >
                Tạo biểu mẫu trắng
              </Link>
            </div>
            <table className="w-full text-sm">
              <thead className="border-y border-[#D8E0EA] bg-[#F1F5F9] text-left text-xs font-bold uppercase text-[#475569]">
                <tr>
                  <th className="px-4 py-2">Phiên bản</th>
                  <th className="px-4 py-2">Trạng thái</th>
                  <th className="px-4 py-2">Người tạo</th>
                  <th className="px-4 py-2">Thời điểm tạo</th>
                  <th className="px-4 py-2">Thao tác</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-[#D8E0EA]">
                {thuTuc.danhSachPhienBan.map((p) => (
                  <tr key={p.phienBan} data-testid="phien-ban">
                    <td className="px-4 py-2 tabular-nums">{p.phienBan}</td>
                    <td className={`px-4 py-2 font-medium ${p.trangThai === "ACTIVE" ? "text-[#166534]" : ""}`}>
                      {NHAN_TRANG_THAI_PHIEN_BAN[p.trangThai]}
                    </td>
                    <td className="px-4 py-2">{p.tenNguoiTao ?? "—"}</td>
                    <td className="px-4 py-2 tabular-nums whitespace-nowrap">{formatDateTime(p.ngayTao)}</td>
                    <td className="space-x-3 px-4 py-2 whitespace-nowrap">
                      <button
                        type="button"
                        className="font-semibold text-[#16325C] underline"
                        onClick={() => xem(thuTuc.maThuTuc, p.phienBan)}
                      >
                        Xem trước
                      </button>
                      <Link
                        className="font-semibold text-[#16325C] underline"
                        href={`/bieu-mau/${thuTuc.maThuTuc}/thiet-ke?tu=${p.phienBan}`}
                      >
                        Chỉnh sửa
                      </Link>
                      {p.trangThai !== "ACTIVE" && (
                        <button
                          type="button"
                          disabled={dangGui}
                          className="font-semibold text-[#166534] underline disabled:opacity-60"
                          onClick={() => kichHoat(thuTuc.maThuTuc, p.phienBan)}
                        >
                          Kích hoạt
                        </button>
                      )}
                      {p.trangThai === "DRAFT" && (
                        <button
                          type="button"
                          disabled={dangGui}
                          className="font-semibold text-[#991B1B] underline disabled:opacity-60"
                          onClick={() => xoa(thuTuc.maThuTuc, p.phienBan)}
                        >
                          Xóa
                        </button>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        ))}
    </section>
  );
}
