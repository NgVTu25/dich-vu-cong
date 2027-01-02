/* Trang chi tiết hồ sơ của người dân (SCR-CIT-005). */
import { Suspense } from "react";
import { ChiTietHoSo } from "./ChiTietHoSo";

export default function TrangChiTietHoSo({ params }: { params: Promise<{ id: string }> }) {
  return (
    <Suspense
      fallback={
        <p role="status" className="text-sm text-[#57534E]">
          Đang tải...
        </p>
      }
    >
      <ChiTietHoSo params={params} />
    </Suspense>
  );
}
