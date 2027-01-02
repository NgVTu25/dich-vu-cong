/* Khối đối chiếu tờ khai với dữ liệu dân cư (SCR-OFF-002 mục 6–10, F-OFF-013). */
import { BangDoiChieu, DongTongHop } from "@/components/BangDoiChieu";
import { Alert } from "@/components/ui";
import { formatDateTime } from "@/lib/format";
import { msg } from "@/lib/messages";
import type { DoiChieuHoSo } from "@/lib/types";

type Props = {
  /** null khi chưa có kết quả. */
  doiChieu: DoiChieuHoSo | null;
  loi: string | null;
  dangTai: boolean;
  onKiemTraLai: () => void;
};

export function KhoiDoiChieu({ doiChieu, loi, dangTai, onKiemTraLai }: Props) {
  if (doiChieu && !doiChieu.coAnhXa) return null;
  return (
    <section className="gov-sheet space-y-3 p-5" data-testid="verification">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <h2 className="text-base font-bold text-[#16325C]">Đối chiếu dữ liệu dân cư</h2>
        <button
          type="button"
          disabled={dangTai}
          onClick={onKiemTraLai}
          className="rounded border border-[#16325C] bg-white px-3 py-1.5 text-sm font-semibold text-[#16325C] hover:bg-[#F1F5F9] disabled:opacity-60"
        >
          Kiểm tra lại
        </button>
      </div>
      {dangTai && (
        <p role="status" className="text-sm text-[#475569]">
          Đang đối chiếu...
        </p>
      )}
      {loi && <Alert>{loi}</Alert>}
      {doiChieu && (
        <>
          <p className="text-xs tabular-nums text-[#475569]">
            Đối chiếu lúc {formatDateTime(doiChieu.thoiDiemDoiChieu)}
          </p>
          <DongTongHop tongHop={doiChieu.tongHop} />
          {doiChieu.danhSachDoiTuong.map((d) => (
            <div key={d.maDoiTuong} className="space-y-2">
              <h3 className="text-sm font-semibold text-[#172030]">
                {d.nhan}
                {d.soCccd && <span className="tabular-nums"> – {d.soCccd}</span>}
              </h3>
              {!d.coDuLieu && <p className="text-sm font-medium text-[#92400E]">{msg("MSG-I004", d.nhan)}</p>}
              <BangDoiChieu mucDoiChieu={doiChieu.mucDoiChieu.filter((m) => m.doiTuong === d.maDoiTuong)} />
            </div>
          ))}
        </>
      )}
    </section>
  );
}
