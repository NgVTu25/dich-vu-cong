/* Trang nộp hồ sơ trực tuyến (SCR-CIT-003). */
import { Suspense } from "react";
import { NopHoSo } from "./NopHoSo";

export default function TrangNopHoSo({ params }: { params: Promise<{ maThuTuc: string }> }) {
  return (
    <Suspense
      fallback={
        <p role="status" className="text-sm text-[#57534E]">
          Đang tải...
        </p>
      }
    >
      <NopHoSo params={params} />
    </Suspense>
  );
}
