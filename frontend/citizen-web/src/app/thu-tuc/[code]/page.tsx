/*
 * Trang chi tiết thủ tục. `params` là Promise (Next.js 16), được đọc trong component client bên trong <Suspense>
 * để Next.js vẫn prerender được phần khung tĩnh của trang.
 */
import { Suspense } from "react";
import { ProcedureDetail } from "./ProcedureDetail";

export default function ProcedurePage({ params }: PageProps<"/thu-tuc/[code]">) {
  return (
    <Suspense fallback={<p className="text-gray-500">Đang tải...</p>}>
      <ProcedureDetail params={params} />
    </Suspense>
  );
}
