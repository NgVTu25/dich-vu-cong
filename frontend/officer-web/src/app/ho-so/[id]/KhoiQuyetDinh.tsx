/* Ghi chú và 3 nút phê duyệt, yêu cầu bổ sung, từ chối hồ sơ đang xử lý (SCR-OFF-002, F-OFF-005..007). */
"use client";

import { useState } from "react";
import { Alert, Button } from "@/components/ui";
import { msg } from "@/lib/messages";
import type { QuyetDinh } from "@/lib/types";

const GHI_CHU_TOI_DA = 1000;
const NHAN_BAT_BUOC: Partial<Record<QuyetDinh, string>> = {
  REJECT: "Lý do từ chối",
  REQUEST_SUPPLEMENT: "Nội dung yêu cầu bổ sung",
};

type Props = {
  dangGui: boolean;
  /** Trường thông tin cơ bản lệch dữ liệu dân cư; có thì không cho phê duyệt (QA-50). */
  truongLech: string[];
  /** Trả lỗi của ô ghi chú do API báo, nếu có. */
  onGui: (quyetDinh: QuyetDinh, ghiChu: string) => Promise<string | undefined>;
};

export function KhoiQuyetDinh({ dangGui, truongLech, onGui }: Props) {
  const [ghiChu, setGhiChu] = useState("");
  const [loiGhiChu, setLoiGhiChu] = useState<string>();

  async function khiBam(quyetDinh: QuyetDinh) {
    const noiDung = ghiChu.trim();
    const nhan = NHAN_BAT_BUOC[quyetDinh];
    if (nhan && !noiDung) return setLoiGhiChu(msg("MSG-E001", nhan));
    if (noiDung.length > GHI_CHU_TOI_DA) return setLoiGhiChu(msg("MSG-E007", "Ghi chú / lý do", GHI_CHU_TOI_DA));
    setLoiGhiChu(undefined);
    setLoiGhiChu(await onGui(quyetDinh, noiDung));
  }

  const nutPhu = "rounded border bg-white px-4 py-2 text-sm font-semibold transition-colors disabled:opacity-60";
  return (
    <section className="gov-sheet space-y-4 border-t-[3px] border-t-[#C9971A] p-5" data-testid="decision-form">
      <h2 className="text-base font-bold text-[#172030]">Quyết định xử lý hồ sơ</h2>
      {truongLech.length > 0 && <Alert>{msg("MSG-E021", truongLech.join(", "))}</Alert>}
      <label className="block text-sm">
        <span className="mb-1 block font-semibold text-[#172030]">
          Ghi chú / lý do xử lý (bắt buộc khi yêu cầu bổ sung hoặc từ chối, tối đa 1000 ký tự)
        </span>
        <textarea
          name="ghiChu"
          rows={3}
          value={ghiChu}
          disabled={dangGui}
          onChange={(e) => setGhiChu(e.target.value)}
          aria-invalid={loiGhiChu ? true : undefined}
          className={`w-full rounded border bg-white px-3 py-2 text-[#172030] outline-none focus:border-[#16325C] focus:ring-2 focus:ring-[#16325C]/20 disabled:bg-[#F1F5F9] ${
            loiGhiChu ? "border-[#B91C1C]" : "border-[#CBD5E1]"
          }`}
        />
        {loiGhiChu && (
          <span role="alert" className="mt-1 block text-xs font-medium text-[#B91C1C]" data-testid="note-error">
            {loiGhiChu}
          </span>
        )}
      </label>
      <div className="flex flex-wrap gap-3">
        <Button type="button" disabled={dangGui || truongLech.length > 0} onClick={() => khiBam("APPROVE")}>
          Phê duyệt
        </Button>
        <button
          type="button"
          disabled={dangGui}
          onClick={() => khiBam("REQUEST_SUPPLEMENT")}
          className={`${nutPhu} border-[#9A3412] text-[#9A3412] hover:bg-[#FFF7ED]`}
        >
          Yêu cầu bổ sung
        </button>
        <button
          type="button"
          disabled={dangGui}
          onClick={() => khiBam("REJECT")}
          className={`${nutPhu} border-[#B91C1C] text-[#B91C1C] hover:bg-[#FEF2F2]`}
        >
          Từ chối
        </button>
      </div>
    </section>
  );
}
