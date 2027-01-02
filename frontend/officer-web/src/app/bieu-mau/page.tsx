/* Trang danh sách phiên bản biểu mẫu (SCR-OFF-008). */
import { Suspense } from "react";
import { DanhSachBieuMau } from "./DanhSachBieuMau";

export default function TrangBieuMau() {
  return (
    <Suspense
      fallback={
        <p role="status" className="text-sm text-[#475569]">
          Đang tải...
        </p>
      }
    >
      <DanhSachBieuMau />
    </Suspense>
  );
}
