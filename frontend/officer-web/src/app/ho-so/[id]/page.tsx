/* Trang chi tiết hồ sơ phía cán bộ (SCR-OFF-002). */
import { Suspense } from "react";
import { ChiTietHoSo } from "./ChiTietHoSo";

export default function TrangChiTietHoSo({ params }: { params: Promise<{ id: string }> }) {
  return (
    <Suspense
      fallback={
        <p role="status" className="text-sm text-[#475569]">
          Đang tải...
        </p>
      }
    >
      <ChiTietHoSo params={params} />
    </Suspense>
  );
}
