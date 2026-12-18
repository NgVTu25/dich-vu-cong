/* SCR-OFF-002 – Chi tiết hồ sơ phía cán bộ (DD-SCR-OFF-002). */
import { Suspense } from "react";
import { ApplicationDetailView } from "./ApplicationDetailView";

export default function ApplicationPage({ params }: PageProps<"/ho-so/[id]">) {
  return (
    <Suspense fallback={<p className="text-gray-500">Đang tải...</p>}>
      <ApplicationDetailView params={params} />
    </Suspense>
  );
}
