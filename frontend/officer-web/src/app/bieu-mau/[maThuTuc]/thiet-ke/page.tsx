/* Trang thiết kế biểu mẫu của một thủ tục (SCR-OFF-009). */
import { Suspense } from "react";
import { ThietKeBieuMau } from "./ThietKeBieuMau";

export default function TrangThietKe({ params }: { params: Promise<{ maThuTuc: string }> }) {
  return (
    <Suspense
      fallback={
        <p role="status" className="text-sm text-[#475569]">
          Đang tải...
        </p>
      }
    >
      <ThietKeBieuMau params={params} />
    </Suspense>
  );
}
