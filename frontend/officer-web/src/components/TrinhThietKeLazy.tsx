/* Nạp trình thiết kế chỉ ở trình duyệt và tách bundle riêng. */
"use client";

import dynamic from "next/dynamic";

export const TrinhThietKeLazy = dynamic(() => import("./TrinhThietKe"), {
  ssr: false,
  loading: () => (
    <p role="status" className="text-sm">
      Đang tải trình thiết kế...
    </p>
  ),
});
