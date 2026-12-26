/* Trang nộp bổ sung hồ sơ theo yêu cầu của cán bộ (SCR-CIT-009). */
"use client";

import { use } from "react";
import { KeKhai } from "@/components/KeKhai";

export function BoSungHoSo({ params }: { params: Promise<{ id: string }> }) {
  return <KeKhai idBoSung={decodeURIComponent(use(params).id)} />;
}
