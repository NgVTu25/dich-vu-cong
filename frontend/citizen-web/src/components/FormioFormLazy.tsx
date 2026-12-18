/*
 * Nạp Form.io chỉ ở trình duyệt (ssr: false) và tách thành bundle riêng: trang khác không phải tải thư viện nặng
 * này. Trong lúc chờ hiển thị dòng "Đang tải biểu mẫu...".
 */
"use client";

import dynamic from "next/dynamic";

export const FormioFormLazy = dynamic(() => import("./FormioForm"), {
  ssr: false,
  loading: () => <p className="text-sm text-gray-500">Đang tải biểu mẫu...</p>,
});

export type { FormioInstance } from "./FormioForm";
