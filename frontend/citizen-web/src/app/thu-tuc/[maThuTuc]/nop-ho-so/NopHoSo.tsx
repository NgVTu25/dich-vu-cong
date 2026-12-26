/* Trang nộp hồ sơ mới của một thủ tục (SCR-CIT-003). */
"use client";

import { use } from "react";
import { KeKhai } from "@/components/KeKhai";

export function NopHoSo({ params }: { params: Promise<{ maThuTuc: string }> }) {
  return <KeKhai maThuTuc={decodeURIComponent(use(params).maThuTuc)} />;
}
