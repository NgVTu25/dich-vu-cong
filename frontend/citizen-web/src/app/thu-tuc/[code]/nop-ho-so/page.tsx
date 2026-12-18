/* SCR-CIT-003 – Nộp hồ sơ trực tuyến (DD-SCR-CIT-003). */
import { Suspense } from "react";
import { SubmitApplication } from "./SubmitApplication";

export default function SubmitPage({ params }: PageProps<"/thu-tuc/[code]/nop-ho-so">) {
  return (
    <Suspense fallback={<p className="text-gray-500">Đang tải...</p>}>
      <SubmitApplication params={params} />
    </Suspense>
  );
}
