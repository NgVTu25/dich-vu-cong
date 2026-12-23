/* Trang danh sách tài khoản người dân theo trạng thái (SCR-OFF-004). */
"use client";

import Link from "next/link";
import { useEffect, useState } from "react";
import { useRequireAuth } from "@/components/AuthProvider";
import { Pager } from "@/components/Pager";
import { Alert } from "@/components/ui";
import { layDanhSachTaiKhoan, NHAN_TRANG_THAI } from "@/lib/tai-khoan";
import { ApiError } from "@/lib/api";
import { formatDateTime } from "@/lib/format";
import { msg } from "@/lib/messages";
import type { KetQuaTrang, TaiKhoanTomTat, TrangThaiNguoiDung } from "@/lib/types";

const FILTERS: TrangThaiNguoiDung[] = ["PENDING", "ACTIVE", "REJECTED"];

type LoadedPage = {
  key: string;
  data: KetQuaTrang<TaiKhoanTomTat> | null;
  error: string | null;
};

export default function TrangTaiKhoan() {
  const user = useRequireAuth();
  const [trangThai, setTrangThai] = useState<TrangThaiNguoiDung>("PENDING");
  const [trang, setTrang] = useState(0);
  const [loaded, setLoaded] = useState<LoadedPage | null>(null);

  const reqKey = `${trangThai}:${trang}`;

  useEffect(() => {
    if (!user) return;
    let cancelled = false;
    layDanhSachTaiKhoan(trangThai, trang)
      .then((data) => {
        if (!cancelled) setLoaded({ key: reqKey, data, error: null });
      })
      .catch((e) => {
        if (!cancelled) {
          setLoaded({
            key: reqKey,
            data: null,
            error: e instanceof ApiError ? e.message : msg("MSG-E999"),
          });
        }
      });
    return () => {
      cancelled = true;
    };
  }, [user, trangThai, trang, reqKey]);

  if (!user) {
    return (
      <p role="status" className="text-sm text-[#475569]">
        Đang tải...
      </p>
    );
  }

  const loadingList = loaded?.key !== reqKey;
  const data = loadingList ? null : loaded.data;
  const error = loadingList ? null : loaded.error;

  return (
    <section className="space-y-4">
      <div className="gov-sheet flex flex-wrap items-end justify-between gap-3 border-t-[3px] border-t-[#16325C] px-5 py-4">
        <div>
          <h1 className="font-official text-2xl font-bold text-[#172030]">Duyệt tài khoản người dân</h1>
          {data && (
            <p className="mt-0.5 text-xs text-[#475569]">
              Tổng số: <span className="tabular-nums font-semibold text-[#172030]">{data.tongSo}</span> tài khoản
            </p>
          )}
        </div>
        <div className="flex flex-wrap items-end gap-3">
          <label className="text-sm">
            <span className="mr-2 font-semibold text-[#172030]">Trạng thái</span>
            <select
              data-testid="status-filter"
              className="rounded border border-[#CBD5E1] bg-white px-2.5 py-1.5 text-sm text-[#172030] outline-none transition-colors focus:border-[#16325C] focus:ring-2 focus:ring-[#16325C]/20"
              value={trangThai}
              onChange={(e) => {
                setTrangThai(e.target.value as TrangThaiNguoiDung);
                setTrang(0);
              }}
            >
              {FILTERS.map((s) => (
                <option key={s} value={s}>
                  {NHAN_TRANG_THAI[s]}
                </option>
              ))}
            </select>
          </label>
        </div>
      </div>

      {error && <Alert>{error}</Alert>}

      {loadingList && (
        <p role="status" className="gov-sheet p-5 text-sm text-[#475569]">
          Đang tải...
        </p>
      )}

      {!loadingList && data && data.danhSach.length === 0 && (
        <p className="gov-sheet p-5 text-sm text-[#475569]">Không có tài khoản.</p>
      )}

      {!loadingList && data && data.danhSach.length > 0 && (
        <div className="gov-sheet overflow-x-auto">
          <table className="w-full text-sm" data-testid="account-table">
            <thead className="border-b border-[#D8E0EA] bg-[#F1F5F9] text-left text-xs font-bold uppercase tracking-wide text-[#475569]">
              <tr>
                <th className="px-4 py-2.5">Họ tên</th>
                <th className="px-4 py-2.5">Số CCCD</th>
                <th className="px-4 py-2.5">Điện thoại</th>
                <th className="px-4 py-2.5">Email</th>
                <th className="px-4 py-2.5">Ngày đăng ký</th>
                <th className="px-4 py-2.5">Dữ liệu dân cư</th>
                <th className="px-4 py-2.5">Trạng thái</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-[#D8E0EA]">
              {data.danhSach.map((a) => (
                <tr key={a.id} data-testid="account-row" className="hover:bg-[#F8FAFC]">
                  <td className="px-4 py-2.5 font-medium whitespace-nowrap">
                    <Link href={`/tai-khoan/${a.id}`} className="font-semibold text-[#16325C] hover:underline">
                      {a.hoTen}
                    </Link>
                  </td>
                  <td className="px-4 py-2.5 font-mono tabular-nums whitespace-nowrap">{a.soCccd}</td>
                  <td className="px-4 py-2.5 tabular-nums whitespace-nowrap">{a.soDienThoai || "—"}</td>
                  <td className="px-4 py-2.5">{a.email || "—"}</td>
                  <td className="px-4 py-2.5 tabular-nums whitespace-nowrap">{formatDateTime(a.ngayTao)}</td>
                  <td
                    className={`px-4 py-2.5 font-medium whitespace-nowrap ${
                      a.coDuLieuDanCu ? "text-[#166534]" : "bg-[#FEFCE8] text-[#92400E]"
                    }`}
                    data-testid="in-registry"
                  >
                    {a.coDuLieuDanCu ? "Có" : "Không có"}
                  </td>
                  <td className="px-4 py-2.5 font-medium whitespace-nowrap">{NHAN_TRANG_THAI[a.trangThai]}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      {!loadingList && data && (
        <Pager
          page={trang}
          totalPages={data.tongSoTrang}
          onChange={setTrang}
        />
      )}
    </section>
  );
}
