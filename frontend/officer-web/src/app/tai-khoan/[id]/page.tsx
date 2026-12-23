/* Trang duyệt tài khoản người dân theo định danh (SCR-OFF-005). */
import { Suspense } from "react";
import { XetDuyetTaiKhoan } from "./XetDuyetTaiKhoan";

export default function TrangXetDuyetTaiKhoan({ params }: { params: Promise<{ id: string }> }) {
  return (
    <Suspense
      fallback={
        <p role="status" className="text-sm text-[#475569]">
          Đang tải...
        </p>
      }
    >
      <XetDuyetTaiKhoan params={params} />
    </Suspense>
  );
}
