/* Thông tin chung, tờ khai chỉ đọc, giấy tờ đính kèm và lịch sử của một hồ sơ (SCR-OFF-002). */
"use client";

import Link from "next/link";
import { use, useEffect, useState } from "react";
import { AnhXemTruoc } from "@/components/AnhXemTruoc";
import { useRequireAuth } from "@/components/AuthProvider";
import { BieuMauLazy } from "@/components/BieuMauLazy";
import { NhanGiayTo } from "@/components/NhanGiayTo";
import { NhanTrangThai } from "@/components/NhanTrangThai";
import { Alert, Button, Notice } from "@/components/ui";
import { ApiError } from "@/lib/api";
import { formatDate, formatDateTime, formatSize } from "@/lib/format";
import {
  guiQuyetDinh,
  layDoiChieu,
  layHoSo,
  NHAN_THAO_TAC,
  NHAN_TRANG_THAI_HO_SO,
  taiTepVe,
  tiepNhanHoSo,
} from "@/lib/ho-so";
import { msg, type MessageId } from "@/lib/messages";
import type { DoiChieuHoSo, GiayToYeuCau, HoSoChiTiet, QuyetDinh, ThongTinTep } from "@/lib/types";
import { KhoiDoiChieu } from "./KhoiDoiChieu";
import { KhoiQuyetDinh } from "./KhoiQuyetDinh";

const THONG_BAO_QUYET_DINH: Record<QuyetDinh, MessageId> = {
  APPROVE: "MSG-I009",
  REJECT: "MSG-I010",
  REQUEST_SUPPLEMENT: "MSG-I011",
};

const layThongBaoLoi = (e: unknown) => (e instanceof ApiError ? e.message : msg("MSG-E999"));

export function ChiTietHoSo({ params }: { params: Promise<{ id: string }> }) {
  const { id } = use(params);
  const user = useRequireAuth();
  const [hoSo, setHoSo] = useState<HoSoChiTiet | null>(null);
  const [loi, setLoi] = useState<string | null>(null);
  const [thongBao, setThongBao] = useState<string | null>(null);
  const [dangGui, setDangGui] = useState(false);
  const [doiChieu, setDoiChieu] = useState<DoiChieuHoSo | null>(null);
  const [loiDoiChieu, setLoiDoiChieu] = useState<string | null>(null);
  // Tăng lên để đối chiếu lại với dữ liệu dân cư mới nhất (QA-31).
  const [lanDoiChieu, setLanDoiChieu] = useState(0);
  const [lanDaTraLoi, setLanDaTraLoi] = useState(-1);

  useEffect(() => {
    if (!user) return;
    let daHuy = false;
    layHoSo(id)
      .then((ketQua) => {
        if (daHuy) return;
        setHoSo(ketQua);
        // Xóa thông báo đến muộn từ lần mở trang trước.
        setLoi(null);
        setThongBao(null);
      })
      .catch((e) => !daHuy && setLoi(layThongBaoLoi(e)));
    return () => {
      daHuy = true;
      // Next.js giữ trang đã rời ở dạng ẩn, nên phải tự xóa để lần mở sau tải lại hồ sơ mới nhất.
      setHoSo(null);
      setLoi(null);
      setThongBao(null);
    };
  }, [user, id]);

  // Tải riêng: đối chiếu lỗi không được chặn phần còn lại của hồ sơ.
  useEffect(() => {
    if (!user) return;
    let daHuy = false;
    layDoiChieu(id)
      .then((ketQua) => {
        if (daHuy) return;
        setDoiChieu(ketQua);
        setLoiDoiChieu(null);
      })
      .catch((e) => {
        if (daHuy) return;
        setDoiChieu(null);
        setLoiDoiChieu(layThongBaoLoi(e));
      })
      .finally(() => !daHuy && setLanDaTraLoi(lanDoiChieu));
    return () => {
      daHuy = true;
    };
  }, [user, id, lanDoiChieu]);

  // Xóa kết quả khi rời trang (trang được giữ ẩn), không xóa khi chỉ bấm [Kiểm tra lại].
  useEffect(
    () => () => {
      setDoiChieu(null);
      setLoiDoiChieu(null);
      setLanDaTraLoi(-1);
    },
    [id],
  );

  const doiChieuLai = () => setLanDoiChieu((n) => n + 1);

  // Trang dài, thông báo nằm trên cùng còn nút bấm ở cuối trang.
  useEffect(() => {
    if (loi || thongBao) window.scrollTo(0, 0);
  }, [loi, thongBao]);

  const khiTaiVe = (tep: ThongTinTep) => {
    setLoi(null);
    taiTepVe(id, tep).catch((e) => setLoi(layThongBaoLoi(e)));
  };

  /** Chạy một thao tác xử lý rồi hiện hồ sơ mới; trả lỗi của ô ghi chú, nếu có. */
  async function xuLy(thaoTac: Promise<HoSoChiTiet | null>, maThongBao: MessageId) {
    setLoi(null);
    setThongBao(null);
    setDangGui(true);
    try {
      const hoSoMoi = await thaoTac;
      if (!hoSoMoi) return;
      setHoSo(hoSoMoi);
      setThongBao(msg(maThongBao));
    } catch (e) {
      if (e instanceof ApiError && e.fields?.ghiChu) return e.fields.ghiChu;
      setLoi(layThongBaoLoi(e));
      // Dữ liệu dân cư đã đổi sau lần đối chiếu trên màn hình.
      if (e instanceof ApiError && e.code === "MSG-E021") doiChieuLai();
      // 409: cán bộ khác đã xử lý trước; tải lại không được thì giữ nguyên thông báo lỗi.
      if (e instanceof ApiError && e.status === 409)
        await layHoSo(id)
          .then(setHoSo)
          .catch(() => {});
    } finally {
      setDangGui(false);
    }
  }

  // Danh mục giấy tờ có thể đổi sau khi nộp; tệp mang mã cũ vẫn phải hiện để cán bộ không bỏ sót.
  const maGiayToCu = new Set(hoSo?.tepDinhKem.map((t) => t.maGiayTo));
  hoSo?.giayToYeuCau.forEach((g) => maGiayToCu.delete(g.maGiayTo));
  const danhSachGiayTo: GiayToYeuCau[] = [
    ...(hoSo?.giayToYeuCau ?? []),
    ...[...maGiayToCu].map((ma) => ({
      maGiayTo: ma,
      tenGiayTo: ma,
      batBuoc: false,
      ghiChu: "không còn trong danh mục",
    })),
  ];

  const lanNopDau = hoSo?.lichSu.find((s) => s.thaoTac === "SUBMIT")?.ngayTao;
  const laTepBoSung = (tep: ThongTinTep) => !!lanNopDau && new Date(tep.ngayTai) > new Date(lanNopDau);

  const tieuDe = "mb-3 text-base font-bold text-[#16325C]";
  return (
    <article className="space-y-5">
      <Link href="/ho-so" className="inline-block text-sm font-medium text-[#16325C] hover:underline">
        ← Danh sách hồ sơ
      </Link>
      {thongBao && <Notice>{thongBao}</Notice>}
      {loi && <Alert>{loi}</Alert>}
      {!hoSo && !loi && (
        <p role="status" className="text-sm text-[#475569]">
          Đang tải...
        </p>
      )}
      {hoSo && (
        <>
          <div className="gov-sheet border-t-[3px] border-t-[#16325C] p-5">
            <h1 className="font-official text-2xl font-bold text-[#172030]">{hoSo.tenThuTuc}</h1>
            <dl
              data-testid="application-info"
              className="mt-4 grid gap-x-6 gap-y-2 border-t border-[#D8E0EA] pt-4 text-sm md:grid-cols-[180px_1fr] [&_dt]:font-semibold [&_dt]:text-[#475569]"
            >
              <dt>Mã hồ sơ</dt>
              <dd className="font-mono font-semibold tabular-nums">{hoSo.maHoSo}</dd>
              <dt>Người nộp</dt>
              <dd className="tabular-nums">
                {hoSo.hoTenNguoiNop} – CCCD {hoSo.soCccdNguoiNop}
              </dd>
              <dt>Trạng thái</dt>
              <dd>
                <NhanTrangThai trangThai={hoSo.trangThai} />
              </dd>
              <dt>Ngày nộp</dt>
              <dd className="tabular-nums">{formatDateTime(hoSo.ngayNop)}</dd>
              <dt>Hạn giải quyết</dt>
              <dd className="tabular-nums">{formatDate(hoSo.hanGiaiQuyet)}</dd>
              {hoSo.tenCanBoXuLy && (
                <>
                  <dt>Cán bộ phụ trách</dt>
                  <dd>{hoSo.tenCanBoXuLy}</dd>
                </>
              )}
              {hoSo.ghiChuCanBo && (
                <>
                  <dt>Ghi chú cán bộ</dt>
                  <dd className="whitespace-pre-wrap">{hoSo.ghiChuCanBo}</dd>
                </>
              )}
            </dl>
            {hoSo.trangThai === "SUBMITTED" && (
              <Button
                type="button"
                className="mt-4"
                disabled={dangGui}
                onClick={() => xuLy(tiepNhanHoSo(id), "MSG-I008")}
              >
                Tiếp nhận xử lý
              </Button>
            )}
          </div>

          <section className="gov-sheet p-5">
            <h2 className={tieuDe}>Tờ khai</h2>
            <BieuMauLazy bieuMau={hoSo.bieuMau} duLieuToKhai={hoSo.duLieuToKhai} />
          </section>

          <section className="gov-sheet p-5 text-sm">
            <h2 className={tieuDe}>Thành phần hồ sơ</h2>
            {danhSachGiayTo.length === 0 && (
              <p className="text-[#475569]">Thủ tục này không yêu cầu giấy tờ đính kèm.</p>
            )}
            <ul className="divide-y divide-[#D8E0EA]" data-testid="document-list">
              {danhSachGiayTo.map((g) => {
                const danhSachTep = hoSo.tepDinhKem.filter((t) => t.maGiayTo === g.maGiayTo);
                return (
                  <li key={g.maGiayTo} className="space-y-2 py-3">
                    <p className="font-medium">
                      {g.tenGiayTo} <NhanGiayTo giayTo={g} />
                    </p>
                    {danhSachTep.length === 0 && <p className="text-xs text-[#475569]">Không có tệp</p>}
                    {danhSachTep.map((t) => (
                      <div key={t.id} className="space-y-2">
                        <button
                          type="button"
                          className="font-medium text-[#16325C] hover:underline"
                          onClick={() => khiTaiVe(t)}
                        >
                          {t.tenTep}
                        </button>{" "}
                        <span className="text-xs tabular-nums text-[#475569]">({formatSize(t.dungLuong)})</span>
                        {laTepBoSung(t) && (
                          <span className="ml-2 rounded border border-[#FED7AA] bg-[#FFF7ED] px-1.5 py-0.5 text-xs font-semibold text-[#9A3412]">
                            Bổ sung {formatDateTime(t.ngayTai)}
                          </span>
                        )}
                        {t.loaiTep.startsWith("image/") && (
                          <div>
                            <AnhXemTruoc idHoSo={id} tep={t} />
                          </div>
                        )}
                      </div>
                    ))}
                  </li>
                );
              })}
            </ul>
          </section>

          <KhoiDoiChieu
            doiChieu={doiChieu}
            loi={loiDoiChieu}
            dangTai={lanDaTraLoi !== lanDoiChieu}
            onKiemTraLai={doiChieuLai}
          />

          {hoSo.trangThai === "IN_REVIEW" && (
            <KhoiQuyetDinh
              dangGui={dangGui}
              truongLech={doiChieu?.truongLech ?? []}
              onGui={(quyetDinh, ghiChu) => xuLy(guiQuyetDinh(id, quyetDinh, ghiChu), THONG_BAO_QUYET_DINH[quyetDinh])}
            />
          )}

          <section className="gov-sheet overflow-x-auto p-5">
            <h2 className={tieuDe}>Lịch sử xử lý</h2>
            <table
              className="w-full text-sm [&_td]:py-2 [&_td]:pr-4 [&_th]:py-2 [&_th]:pr-4"
              data-testid="application-history"
            >
              <thead className="border-b border-[#D8E0EA] text-left text-xs font-bold uppercase text-[#475569]">
                <tr>
                  <th>Thời gian</th>
                  <th>Thao tác</th>
                  <th>Người thực hiện</th>
                  <th>Trạng thái</th>
                  <th>Ghi chú</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-[#D8E0EA]">
                {hoSo.lichSu.map((s, i) => (
                  <tr key={i}>
                    <td className="tabular-nums whitespace-nowrap">{formatDateTime(s.ngayTao)}</td>
                    <td>{NHAN_THAO_TAC[s.thaoTac] ?? s.thaoTac}</td>
                    <td>{s.tenNguoiThucHien}</td>
                    <td>{NHAN_TRANG_THAI_HO_SO[s.trangThaiSau]}</td>
                    <td>{s.ghiChu}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </section>
        </>
      )}
    </article>
  );
}
