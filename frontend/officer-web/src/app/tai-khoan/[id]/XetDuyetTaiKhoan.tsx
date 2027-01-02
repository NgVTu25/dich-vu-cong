/* Màn hình chi tiết đối chiếu dân cư và phê duyệt tài khoản người dân (SCR-OFF-005). */
"use client";

import Link from "next/link";
import { use, useEffect, useState } from "react";
import { useRequireAuth } from "@/components/AuthProvider";
import { Alert, Notice } from "@/components/ui";
import { BangDoiChieu, DongTongHop } from "@/components/BangDoiChieu";
import { layTaiKhoan, xetDuyetTaiKhoan } from "@/lib/tai-khoan";
import { ApiError } from "@/lib/api";
import { msg } from "@/lib/messages";
import type { TaiKhoanChiTiet } from "@/lib/types";
import { QuyetDinhTaiKhoan } from "./QuyetDinhTaiKhoan";
import { ThongTinTaiKhoan } from "./ThongTinTaiKhoan";

const GHI_CHU_TOI_DA = 500;

function errorText(err: unknown): string {
  return err instanceof ApiError ? err.message : msg("MSG-E999");
}

type LoadedDetail = {
  id: string;
  chiTiet: TaiKhoanChiTiet | null;
  loadError: string | null;
};

export function XetDuyetTaiKhoan({ params }: { params: Promise<{ id: string }> }) {
  const { id } = use(params);
  const user = useRequireAuth();
  const [loaded, setLoaded] = useState<LoadedDetail | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [ghiChu, setGhiChu] = useState("");
  const [loiGhiChu, setLoiGhiChu] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    if (!user) return;
    let cancelled = false;
    layTaiKhoan(id)
      .then((chiTiet) => {
        if (cancelled) return;
        setLoaded({ id, chiTiet, loadError: null });
        // Xóa thông báo đến muộn từ lần mở trang trước.
        setError(null);
        setNotice(null);
        setLoiGhiChu(null);
      })
      .catch((e) => {
        if (!cancelled) setLoaded({ id, chiTiet: null, loadError: errorText(e) });
      });
    return () => {
      cancelled = true;
      // Next.js giữ trang đã rời ở dạng ẩn, nên phải tự xóa để lần mở sau không còn dữ liệu cũ.
      setLoaded(null);
      setError(null);
      setNotice(null);
      setGhiChu("");
      setLoiGhiChu(null);
    };
  }, [user, id]);

  const current = loaded?.id === id ? loaded : null;
  const chiTiet = current?.chiTiet ?? null;
  const loadError = current?.loadError ?? null;

  async function guiQuyetDinh(quyetDinh: "APPROVE" | "REJECT") {
    if (busy || !chiTiet) return;
    if (quyetDinh === "APPROVE" && !chiTiet.khopThongTinCoBan) return;

    const trimmed = ghiChu.trim();
    if (quyetDinh === "REJECT") {
      setError(null);
      setNotice(null);
      setLoiGhiChu(null);
      if (!trimmed) {
        setLoiGhiChu(msg("MSG-E001", "Lý do từ chối"));
        return;
      }
      if (trimmed.length > GHI_CHU_TOI_DA) {
        setLoiGhiChu(msg("MSG-E007", "Lý do từ chối", GHI_CHU_TOI_DA));
        return;
      }
    }

    if (!window.confirm(quyetDinh === "APPROVE" ? "Duyệt tài khoản này?" : "Từ chối tài khoản này?")) return;

    setError(null);
    setNotice(null);
    setLoiGhiChu(null);
    setBusy(true);
    try {
      const updated = await xetDuyetTaiKhoan(id, quyetDinh, quyetDinh === "REJECT" ? trimmed : undefined);
      setLoaded({ id, chiTiet: updated, loadError: null });
      setNotice(msg(quyetDinh === "APPROVE" ? "MSG-I006" : "MSG-I007"));
    } catch (e) {
      if (e instanceof ApiError && e.status === 400 && e.fields?.ghiChu) {
        setLoiGhiChu(e.fields.ghiChu);
      } else {
        setError(errorText(e));
        if (e instanceof ApiError && (e.status === 409 || e.code === "MSG-E021")) {
          try {
            const latest = await layTaiKhoan(id);
            setLoaded({ id, chiTiet: latest, loadError: null });
          } catch {
            // Giữ nguyên thông báo lỗi nếu không tải lại được chi tiết.
          }
        }
      }
    } finally {
      setBusy(false);
    }
  }

  const backLink = (
    <Link href="/tai-khoan" className="inline-block text-sm font-medium text-[#16325C] hover:underline">
      ← Danh sách tài khoản
    </Link>
  );

  if (!user) {
    return (
      <p role="status" className="text-sm text-[#475569]">
        Đang tải...
      </p>
    );
  }

  if (!chiTiet) {
    return loadError ? (
      <div className="space-y-3">
        {backLink}
        <Alert>{loadError}</Alert>
      </div>
    ) : (
      <p role="status" className="text-sm text-[#475569]">
        Đang tải...
      </p>
    );
  }

  const a = chiTiet.taiKhoan;

  return (
    <article className="space-y-5">
      {backLink}
      <div className="gov-sheet border-t-[3px] border-t-[#16325C] p-5">
        <h1 className="font-official text-2xl font-bold text-[#172030]">Duyệt tài khoản: {a.hoTen}</h1>
      </div>

      {notice && <Notice>{notice}</Notice>}
      {error && <Alert>{error}</Alert>}

      <ThongTinTaiKhoan chiTiet={chiTiet} />

      <section className="gov-sheet space-y-3 p-5">
        <h2 className="border-l-4 border-l-[#16325C] pl-2.5 text-base font-bold text-[#16325C]">
          Đối chiếu thông tin đăng ký với dữ liệu dân cư
        </h2>
        <DongTongHop tongHop={chiTiet.tongHop} />
        <BangDoiChieu mucDoiChieu={chiTiet.mucDoiChieu} />
      </section>

      {a.trangThai === "PENDING" && (
        <QuyetDinhTaiKhoan
          chiTiet={chiTiet}
          ghiChu={ghiChu}
          loiGhiChu={loiGhiChu}
          busy={busy}
          onDoiGhiChu={setGhiChu}
          onQuyetDinh={guiQuyetDinh}
        />
      )}
    </article>
  );
}
