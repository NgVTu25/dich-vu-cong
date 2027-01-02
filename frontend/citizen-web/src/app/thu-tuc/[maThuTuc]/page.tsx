/* Trang chi tiết thủ tục (SCR-CIT-008). */
import { Suspense } from "react";
import { ChiTietThuTuc } from "./ChiTietThuTuc";

export default function TrangChiTietThuTuc({ params }: { params: Promise<{ maThuTuc: string }> }) {
  return (
    <Suspense
      fallback={
        <p role="status" className="text-sm text-[#57534E]">
          Đang tải...
        </p>
      }
    >
      <ChiTietThuTuc params={params} />
    </Suspense>
  );
}
