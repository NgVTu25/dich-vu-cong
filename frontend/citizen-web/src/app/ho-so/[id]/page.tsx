/* SCR-CIT-005 – Chi tiết hồ sơ (DD-SCR-CIT-005). */
import { Suspense } from "react";
import { ApplicationDetailView } from "./ApplicationDetailView";

export default function ApplicationPage({ params }: PageProps<"/ho-so/[id]">) {
  return (
    <Suspense fallback={<p className="text-gray-500">Đang tải...</p>}>
      <ApplicationDetailView params={params} />
    </Suspense>
  );
}
