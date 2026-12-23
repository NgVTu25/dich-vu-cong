/* Nhãn "(bắt buộc)" hoặc ghi chú đứng sau tên giấy tờ. */
import type { GiayToYeuCau } from "@/lib/types";

export function NhanGiayTo({ giayTo }: { giayTo: GiayToYeuCau }) {
  return giayTo.batBuoc ? (
    <b className="text-[#A61C1C]">(bắt buộc)</b>
  ) : (
    <i className="text-[#57534E]">({giayTo.ghiChu || "nếu có"})</i>
  );
}
