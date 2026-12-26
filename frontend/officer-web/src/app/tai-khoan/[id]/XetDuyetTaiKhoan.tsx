/* Màn hình chi tiết đối chiếu dân cư và phê duyệt tài khoản người dân (SCR-OFF-005). */
"use client";

import Link from "next/link";
import { use, useEffect, useState } from "react";
import { useRequireAuth } from "@/components/AuthProvider";
import { Alert, Button, Notice } from "@/components/ui";
import { BangDoiChieu, DongTongHop } from "@/components/BangDoiChieu";
import { layTaiKhoan, NHAN_TRANG_THAI, xetDuyetTaiKhoan } from "@/lib/tai-khoan";
import { ApiError } from "@/lib/api";
import { formatDate, formatDateTime } from "@/lib/format";
import { msg } from "@/lib/messages";
import type { TaiKhoanChiTiet } from "@/lib/types";

const GIOI_TINH: Record<string, string> = { NAM: "Nam", NU: "Nữ", KHAC: "Khác" };
const QUAN_HE: Record<string, string> = {
  CHU_HO: "Chủ hộ",
  VO_CHONG: "Vợ/chồng",
  CON: "Con",
  BO_ME: "Bố/mẹ",
  ANH_CHI_EM: "Anh/chị/em",
  ONG_BA: "Ông/bà",
  CHAU: "Cháu",
  O_THUE_NHO: "Ở thuê/ở nhờ",
  KHAC: "Khác",
};
const GHI_CHU_TOI_DA = 500;

function errorText(err: unknown): string {
  return err instanceof ApiError ? err.message : msg("MSG-E999");
}

function Row({ label, children }: { label: string; children: React.ReactNode }) {
  return (
    <>
      <dt className="font-medium text-[#475569]">{label}</dt>
      <dd className="text-[#172030]">{children || "—"}</dd>
    </>
  );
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

  const { taiKhoan: a, duLieuDanCu: r } = chiTiet;
  const chuHo = !r?.soCccdChuHo
    ? ""
    : r.soCccdChuHo === r.soCccd
      ? "Đứng tên chủ hộ"
      : `${r.hoTenChuHo ?? ""} (${r.soCccdChuHo})`.trim();

  return (
    <article className="space-y-5">
      {backLink}
      <div className="gov-sheet border-t-[3px] border-t-[#16325C] p-5">
        <h1 className="font-official text-2xl font-bold text-[#172030]">Duyệt tài khoản: {a.hoTen}</h1>
      </div>

      {notice && <Notice>{notice}</Notice>}
      {error && <Alert>{error}</Alert>}

      <section className="gov-sheet p-5">
        <h2 className="mb-3 border-l-4 border-l-[#16325C] pl-2.5 text-base font-bold text-[#16325C]">
          Thông tin đăng ký
        </h2>
        <dl className="grid gap-x-6 gap-y-2 text-sm md:grid-cols-[180px_1fr]" data-testid="account-info">
          <Row label="Họ tên">{a.hoTen}</Row>
          <Row label="Số CCCD">{a.soCccd}</Row>
          <Row label="Điện thoại">{a.soDienThoai}</Row>
          <Row label="Email">{a.email}</Row>
          <Row label="Địa chỉ liên hệ">{[a.diaChiChiTiet, a.tenXa, a.tenTinh].filter(Boolean).join(", ")}</Row>
          <Row label="Ngày đăng ký">{formatDateTime(a.ngayTao)}</Row>
          <Row label="Trạng thái">
            <span data-testid="account-status" className="font-semibold">
              {NHAN_TRANG_THAI[a.trangThai]}
            </span>
          </Row>
          {a.trangThai !== "PENDING" && (
            <>
              <Row label="Người duyệt">{a.tenNguoiDuyet}</Row>
              <Row label="Thời điểm duyệt">{formatDateTime(a.ngayDuyet)}</Row>
              <Row label="Lý do / ghi chú">{a.ghiChuDuyet}</Row>
            </>
          )}
        </dl>
      </section>

      <section className="gov-sheet p-5" data-testid="registry-info">
        <h2 className="mb-3 border-l-4 border-l-[#16325C] pl-2.5 text-base font-bold text-[#16325C]">
          Dữ liệu dân cư
        </h2>
        {r ? (
          <dl className="grid gap-x-6 gap-y-2 text-sm md:grid-cols-[180px_1fr]">
            <Row label="Họ tên">{r.hoTen}</Row>
            <Row label="Ngày sinh">{formatDate(r.ngaySinh)}</Row>
            <Row label="Giới tính">{r.gioiTinh ? (GIOI_TINH[r.gioiTinh] ?? r.gioiTinh) : ""}</Row>
            <Row label="Quê quán">{r.queQuan}</Row>
            <Row label="Thường trú">{r.diaChiThuongTru}</Row>
            <Row label="Nơi ở hiện tại">{r.noiOHienTai}</Row>
            <Row label="Chủ hộ">{chuHo}</Row>
            <Row label="Quan hệ với chủ hộ">{r.quanHeVoiChuHo ? (QUAN_HE[r.quanHeVoiChuHo] ?? r.quanHeVoiChuHo) : ""}</Row>
          </dl>
        ) : (
          <p role="status" className="rounded border border-[#FDE68A] bg-[#FEFCE8] px-3.5 py-2.5 text-sm text-[#92400E]">
            {msg("MSG-I004", "số CCCD này")}
          </p>
        )}
      </section>

      <section className="gov-sheet space-y-3 p-5">
        <h2 className="border-l-4 border-l-[#16325C] pl-2.5 text-base font-bold text-[#16325C]">
          Đối chiếu thông tin đăng ký với dữ liệu dân cư
        </h2>
        <DongTongHop tongHop={chiTiet.tongHop} />
        <BangDoiChieu mucDoiChieu={chiTiet.mucDoiChieu} />
      </section>

      {a.trangThai === "PENDING" && (
        <section className="gov-sheet space-y-4 border-t-[3px] border-t-[#C9971A] p-5" data-testid="review-actions">
          <h2 className="text-base font-bold text-[#172030]">Quyết định phê duyệt tài khoản</h2>
          {!chiTiet.khopThongTinCoBan && (
            <Alert>
              <span data-testid="basic-info-mismatch-warning">
                Không thể phê duyệt do thông tin cơ bản không khớp dữ liệu dân cư: {chiTiet.truongLech.join(", ")}.
                Vui lòng kiểm tra hoặc từ chối tài khoản.
              </span>
            </Alert>
          )}
          <label className="block text-sm">
            <span className="mb-1 block font-semibold text-[#172030]">Lý do từ chối</span>
            <textarea
              name="ghiChu"
              rows={3}
              value={ghiChu}
              disabled={busy}
              onChange={(e) => setGhiChu(e.target.value)}
              aria-invalid={loiGhiChu ? true : undefined}
              className={`w-full rounded border bg-white px-3 py-2 text-[#172030] outline-none transition-colors focus:border-[#16325C] focus:ring-2 focus:ring-[#16325C]/20 disabled:bg-[#F1F5F9] disabled:text-[#475569] ${
                loiGhiChu ? "border-[#B91C1C]" : "border-[#CBD5E1]"
              }`}
            />
            {loiGhiChu && (
              <span className="mt-1 block text-xs font-medium text-[#B91C1C]" data-testid="note-error">
                {loiGhiChu}
              </span>
            )}
          </label>
          <div className="flex flex-wrap gap-3">
            <Button
              type="button"
              data-testid="btn-approve"
              disabled={busy || !chiTiet.khopThongTinCoBan}
              onClick={() => guiQuyetDinh("APPROVE")}
            >
              Duyệt
            </Button>
            <button
              type="button"
              data-testid="btn-reject"
              disabled={busy}
              onClick={() => guiQuyetDinh("REJECT")}
              className="rounded border border-[#B91C1C] bg-white px-4 py-2 text-sm font-semibold text-[#B91C1C] transition-colors hover:bg-[#FEF2F2] disabled:opacity-60"
            >
              Từ chối
            </button>
          </div>
        </section>
      )}
    </article>
  );
}
