/* Nạp Form.io chỉ ở trình duyệt và tách bundle riêng để trang khác không phải tải thư viện này. */
"use client";

import dynamic from "next/dynamic";

export const BieuMauLazy = dynamic(() => import("./BieuMau"), {
  ssr: false,
  loading: () => (
    <p role="status" className="text-sm">
      Đang tải biểu mẫu...
    </p>
  ),
});

export type { BieuMauFormio } from "./BieuMau";
