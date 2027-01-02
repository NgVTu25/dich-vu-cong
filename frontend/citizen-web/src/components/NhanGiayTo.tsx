/* Nhãn "(bắt buộc)" hoặc ghi chú đứng sau tên giấy tờ, kèm liên kết tải mẫu nếu có. */
import type { GiayToYeuCau } from "@/lib/types";

// Tệp mẫu đặt trong public/mau.
const MAU_GIAY_TO: Record<string, string> = { CT01: "/mau/ct01.docx" };

export function NhanGiayTo({ giayTo }: { giayTo: GiayToYeuCau }) {
  const mau = MAU_GIAY_TO[giayTo.maGiayTo];
  return (
    <>
      {giayTo.batBuoc ? (
        <b className="text-[#A61C1C]">(bắt buộc)</b>
      ) : (
        <i className="text-[#57534E]">({giayTo.ghiChu || "nếu có"})</i>
      )}
      {mau && (
        <a href={mau} download className="ml-2 font-semibold text-[#8B1515] underline">
          Tải mẫu {giayTo.maGiayTo}
        </a>
      )}
    </>
  );
}
