/* Trang nộp bổ sung hồ sơ (SCR-CIT-009). */
import { Suspense } from "react";
import { BoSungHoSo } from "./BoSungHoSo";

export default function TrangBoSungHoSo({ params }: { params: Promise<{ id: string }> }) {
  return (
    <Suspense
      fallback={
        <p role="status" className="text-sm text-[#57534E]">
          Đang tải...
        </p>
      }
    >
      <BoSungHoSo params={params} />
    </Suspense>
  );
}
