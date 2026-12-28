/*
 * Kê khai tờ khai, đính kèm giấy tờ, rồi nộp hồ sơ mới (SCR-CIT-003) hoặc nộp bổ sung (SCR-CIT-009). Nộp mới thì tiếp
 * tục bản nháp cũ nếu có; bản nháp mới chỉ được tạo khi lưu, tải tệp hoặc nộp.
 */
"use client";

import Link from "next/link";
import { useCallback, useEffect, useRef, useState } from "react";
import { useAuth } from "@/components/AuthProvider";
import { BieuMauLazy, type BieuMauFormio } from "@/components/BieuMauLazy";
import { DanhSachGiayTo } from "@/components/DanhSachGiayTo";
import { Alert, Button, Notice } from "@/components/ui";
import { YeuCauBoSung } from "@/components/YeuCauBoSung";
import { api, ApiError } from "@/lib/api";
import { apDungDienSan, type TruongDienSan } from "@/lib/dien-san";
import { formatDate } from "@/lib/format";
import { layHoSo, luuHoSoNhap, nopBoSungHoSo, nopHoSo, taiTepLen, taiTepVe, taoHoSoNhap, timHoSoNhap, xoaTep } from "@/lib/ho-so";
import { msg } from "@/lib/messages";
import type { HoSoChiTiet, ThongTinTep, ThuTucChiTiet } from "@/lib/types";

const GHI_CHU_TOI_DA = 1000;

/** Nộp mới theo thủ tục, hoặc bổ sung hồ sơ đã nộp. */
type Props = { maThuTuc: string; idBoSung?: undefined } | { maThuTuc?: undefined; idBoSung: string };
type BanDau = {
  thuTuc: Pick<ThuTucChiTiet, "tenThuTuc" | "giayToYeuCau" | "bieuMau" | "phienBanBieuMau">;
  nhap: HoSoChiTiet | null;
  truongDienSan: TruongDienSan[];
};

const layThongBaoLoi = (e: unknown) => (e instanceof ApiError ? e.message : msg("MSG-E999"));

/** Không lấy được dữ liệu điền sẵn (hoặc thủ tục đã ngừng áp dụng) thì người dân tự nhập. */
const taiDienSan = (maThuTuc: string) =>
  api<{ truong: TruongDienSan[] }>(`/api/du-lieu-dan-cu/toi/dien-san?maThuTuc=${encodeURIComponent(maThuTuc)}`)
    .then((ketQua) => ketQua.truong)
    .catch(() => []);

/** Không gọi API thủ tục khi bổ sung, vì thủ tục có thể đã ngừng áp dụng. */
async function taiBanDau(maThuTuc: string | undefined, idBoSung: string | undefined): Promise<BanDau> {
  if (idBoSung) {
    const hoSo = await layHoSo(idBoSung);
    return { thuTuc: hoSo, nhap: hoSo, truongDienSan: await taiDienSan(hoSo.maThuTuc) };
  }
  const [thuTuc, nhap, truongDienSan] = await Promise.all([
    api<ThuTucChiTiet>(`/api/thu-tuc/${encodeURIComponent(maThuTuc!)}`),
    timHoSoNhap(maThuTuc!),
    taiDienSan(maThuTuc!),
  ]);
  return { thuTuc, nhap, truongDienSan };
}

export function KeKhai(props: Props) {
  const { user, loading } = useAuth();
  const [lanMo, setLanMo] = useState(0);
  // Next.js giữ trang đã rời ở dạng ẩn; đổi key để lần mở sau không còn tờ khai cũ hoặc của người khác.
  useEffect(() => () => setLanMo((n) => n + 1), []);

  if (loading) return <p role="status" className="text-sm text-[#57534E]">Đang tải...</p>;
  if (!user) {
    return (
      <p className="gov-sheet p-5 text-sm">
        Vui lòng <Link href="/dang-nhap" className="font-semibold text-[#A61C1C] underline">đăng nhập</Link> để nộp hồ sơ.
      </p>
    );
  }
  return <NoiDungKeKhai key={`${user.id}:${lanMo}`} {...props} />;
}

function NoiDungKeKhai({ maThuTuc, idBoSung }: Props) {
  const [banDau, setBanDau] = useState<BanDau | null>(null);
  const [ghiChu, setGhiChu] = useState("");
  const [idHoSo, setIdHoSo] = useState<string | null>(null);
  const [tepDinhKem, setTepDinhKem] = useState<ThongTinTep[]>([]);
  const [sanSang, setSanSang] = useState(false);
  const [dangGui, setDangGui] = useState(false);
  const [loi, setLoi] = useState<string | null>(null);
  const [thongBao, setThongBao] = useState<string | null>(null);
  const [loiGiayTo, setLoiGiayTo] = useState<Record<string, string>>({});
  const [daNop, setDaNop] = useState<HoSoChiTiet | null>(null);
  const formio = useRef<BieuMauFormio | null>(null);
  const dangGuiRef = useRef(false);
  const banDaLuu = useRef<string>(undefined);
  const truongDienSan = useRef<TruongDienSan[]>([]);
  const oDaKhoa = useRef(new Set<string>());
  const oDaDien = useRef(new Map<string, unknown>());
  const toKhaiMoi = useRef(false);
  const dienSan = useCallback(() => {
    if (formio.current) {
      apDungDienSan(formio.current, truongDienSan.current, oDaKhoa.current, oDaDien.current, toKhaiMoi.current);
    }
  }, []);

  useEffect(() => {
    let daHuy = false;
    taiBanDau(maThuTuc, idBoSung)
      .then((duLieu) => {
        if (daHuy) return;
        const { nhap } = duLieu;
        truongDienSan.current = duLieu.truongDienSan;
        toKhaiMoi.current = !nhap;
        setBanDau(duLieu);
        setIdHoSo(nhap?.id ?? null);
        setTepDinhKem(nhap?.tepDinhKem ?? []);
      })
      .catch((e) => !daHuy && setLoi(layThongBaoLoi(e)));
    return () => {
      daHuy = true;
    };
  }, [maThuTuc, idBoSung]);

  // Rời trang là xóa tờ khai, nên hỏi lại khi còn thay đổi chưa lưu.
  // shortcut: chưa chặn nút Quay lại và Đăng xuất, làm thêm khi Next.js có cách chặn chuyển trang chung.
  useEffect(() => {
    if (daNop) return;
    const hoiLai = (e: Event) => {
      if (!ghiChu && JSON.stringify(formio.current?.submission.data) === banDaLuu.current) return;
      const laLienKet = e.type === "click" && (e.target as Element).closest('a[href^="/"]:not([target])');
      if (e.type === "beforeunload" || (laLienKet && !window.confirm(msg("MSG-W001")))) e.preventDefault();
    };
    const suKien = ["click", "beforeunload"];
    suKien.forEach((ten) => window.addEventListener(ten, hoiLai, true));
    return () => suKien.forEach((ten) => window.removeEventListener(ten, hoiLai, true));
  }, [daNop, ghiChu]);

  const layDuLieu = () => formio.current?.submission.data ?? {};

  /** Mỗi lúc chỉ chạy một thao tác, nên không thể tạo hai bản nháp khi bấm liên tiếp. */
  async function thucHien(thaoTac: () => Promise<void>) {
    if (dangGuiRef.current) return;
    dangGuiRef.current = true;
    setDangGui(true);
    setLoi(null);
    setThongBao(null);
    try {
      await thaoTac();
    } catch (e) {
      setLoi(layThongBaoLoi(e));
    } finally {
      dangGuiRef.current = false;
      setDangGui(false);
    }
  }

  async function luuToKhai() {
    const banGui = JSON.stringify(layDuLieu());
    const hoSo = idHoSo ? await luuHoSoNhap(idHoSo, layDuLieu()) : await taoHoSoNhap(maThuTuc!, layDuLieu(), banDau!.thuTuc.phienBanBieuMau);
    banDaLuu.current = banGui;
    setIdHoSo(hoSo.id);
    return hoSo.id;
  }

  const ganLoiGiayTo = (maGiayTo: string, noiDung: string) => setLoiGiayTo((cu) => ({ ...cu, [maGiayTo]: noiDung }));

  /** Hết phiên thì báo ở cuối trang, nơi có liên kết đăng nhập lại. */
  function baoLoiGiayTo(maGiayTo: string, e: unknown) {
    if (e instanceof ApiError && e.status === 401) throw e;
    ganLoiGiayTo(maGiayTo, layThongBaoLoi(e));
  }

  const khiLuuNhap = () => thucHien(async () => {
    await luuToKhai();
    setThongBao(msg("MSG-I003"));
  });

  const khiTaiLen = (maGiayTo: string, tep: File) => thucHien(async () => {
    ganLoiGiayTo(maGiayTo, "");
    try {
      const tepMoi = await taiTepLen(idHoSo ?? (await luuToKhai()), maGiayTo, tep);
      setTepDinhKem((cu) => [...cu, tepMoi]);
    } catch (e) {
      baoLoiGiayTo(maGiayTo, e);
    }
  });

  const khiXoa = (tep: ThongTinTep) => thucHien(async () => {
    try {
      await xoaTep(idHoSo!, tep.id);
      setTepDinhKem((cu) => cu.filter((t) => t.id !== tep.id));
    } catch (e) {
      baoLoiGiayTo(tep.maGiayTo, e);
    }
  });

  const khiNop = () => thucHien(async () => {
    try {
      await formio.current!.submit();
    } catch {
      return; // Form.io đã hiện lỗi dưới từng ô và danh sách lỗi ở đầu tờ khai.
    }
    formio.current!.setAlert(false);
    let id = idHoSo;
    try {
      id = await luuToKhai();
      setDaNop(idBoSung ? await nopBoSungHoSo(id, ghiChu) : await nopHoSo(id));
    } catch (e) {
      // Máy chủ có thể đã nhận hồ sơ nhưng phản hồi bị mất, nên đọc lại trước khi báo lỗi.
      const hoSo = id && (await layHoSo(id).catch(() => null));
      if (hoSo && hoSo.trangThai !== (idBoSung ? "NEED_SUPPLEMENT" : "DRAFT")) return setDaNop(hoSo);
      if (e instanceof ApiError && e.code === "MSG-E015" && e.fields) setLoiGiayTo(e.fields);
      throw e;
    }
  });

  if (!banDau) return loi ? <Alert>{loi}</Alert> : <p role="status" className="text-sm text-[#57534E]">Đang tải...</p>;

  const { thuTuc, nhap } = banDau;
  if (daNop) {
    return (
      <div className="gov-sheet space-y-4 p-6" data-testid="submit-success">
        <Notice>{msg(idBoSung ? "MSG-I018" : "MSG-I002", daNop.maHoSo ?? "", formatDate(daNop.hanGiaiQuyet))}</Notice>
        <Link href="/" className="inline-block text-sm font-medium text-[#8B1515] hover:underline">← Danh mục thủ tục</Link>
        <Link href={`/ho-so/${daNop.id}`} className="ml-4 inline-block text-sm font-medium text-[#8B1515] hover:underline">Xem hồ sơ</Link>
      </div>
    );
  }

  if (idBoSung && nhap?.trangThai !== "NEED_SUPPLEMENT") {
    return (
      <div className="space-y-4">
        <Alert>{msg("MSG-E030")}</Alert>
        <Link href={`/ho-so/${idBoSung}`} className="inline-block text-sm font-medium text-[#8B1515] hover:underline">Xem hồ sơ</Link>
      </div>
    );
  }

  const khoa = dangGui || !sanSang;
  const { ngayNop } = nhap ?? {};
  return (
    <article className="space-y-5">
      <Link
        href={idBoSung ? `/ho-so/${idBoSung}` : `/thu-tuc/${encodeURIComponent(maThuTuc!)}`}
        className="inline-block text-sm font-medium text-[#8B1515] hover:underline"
      >
        ← {idBoSung ? `Hồ sơ ${nhap?.maHoSo}` : thuTuc.tenThuTuc}
      </Link>
      <div className="gov-sheet border-t-[3px] border-t-[#A61C1C] px-5 py-4">
        <h1 className="font-official text-2xl font-bold">{idBoSung ? "Bổ sung hồ sơ" : "Nộp hồ sơ"}: {thuTuc.tenThuTuc}</h1>
        {nhap && !idBoSung && <p className="mt-1 text-xs text-[#57534E]">Đang tiếp tục hồ sơ nháp đã lưu.</p>}
      </div>

      {idBoSung && nhap && <YeuCauBoSung hoSo={nhap} />}

      <section className="gov-sheet p-5">
        <h2 className="mb-4 text-base font-bold text-[#7A1111]">Tờ khai điện tử</h2>
        <BieuMauLazy
          bieuMau={nhap?.bieuMau ?? thuTuc.bieuMau}
          duLieuBanDau={nhap?.duLieuToKhai ?? {}}
          onSanSang={(instance) => {
            formio.current = instance;
            dienSan();
            banDaLuu.current = JSON.stringify(instance.submission.data);
            setSanSang(true);
          }}
          onThayDoi={dienSan}
        />
      </section>

      <section className="space-y-2.5">
        <h2 className="text-base font-bold text-[#7A1111]">Thành phần hồ sơ</h2>
        <DanhSachGiayTo
          giayToYeuCau={thuTuc.giayToYeuCau}
          tepDinhKem={tepDinhKem}
          idHoSo={idHoSo}
          khoa={khoa}
          loi={loiGiayTo}
          daNop={(tep) => !!ngayNop && new Date(tep.ngayTai) <= new Date(ngayNop)}
          onTaiLen={khiTaiLen}
          onXoa={khiXoa}
          onTaiVe={(tep) => thucHien(() => taiTepVe(idHoSo!, tep))}
        />
      </section>

      {idBoSung && (
        <label className="gov-sheet block p-5 text-sm">
          <span className="mb-1 block font-semibold text-[#292524]">Ghi chú phản hồi (không bắt buộc, tối đa {GHI_CHU_TOI_DA} ký tự)</span>
          <textarea
            name="ghiChu"
            rows={3}
            maxLength={GHI_CHU_TOI_DA}
            value={ghiChu}
            disabled={khoa}
            onChange={(e) => setGhiChu(e.target.value)}
            className="w-full rounded border border-[#D6CFC2] bg-white px-3 py-2 text-[#1C1917] outline-none focus:border-[#A61C1C] focus:ring-2 focus:ring-[#A61C1C]/20 disabled:bg-[#F5F2EB]"
          />
        </label>
      )}

      {loi && (
        <Alert>
          {loi}
          {loi === msg("MSG-E025") && (
            // Mở thẻ mới để tờ khai chưa lưu ở thẻ này không bị mất.
            <> <Link href="/dang-nhap" target="_blank" className="font-semibold underline">Đăng nhập ở thẻ mới</Link></>
          )}
        </Alert>
      )}
      {thongBao && <Notice>{thongBao}</Notice>}
      <div className="gov-sheet flex flex-wrap items-center justify-end gap-3 px-5 py-4">
        <button
          type="button"
          onClick={khiLuuNhap}
          disabled={khoa}
          className="rounded border border-[#A61C1C] bg-white px-4 py-2 text-sm font-semibold text-[#8B1515] hover:bg-[#FAF5EF] disabled:opacity-60"
        >
          Lưu nháp
        </button>
        <Button type="button" onClick={khiNop} disabled={khoa}>{idBoSung ? "Gửi bổ sung" : "Nộp hồ sơ"}</Button>
      </div>
    </article>
  );
}
