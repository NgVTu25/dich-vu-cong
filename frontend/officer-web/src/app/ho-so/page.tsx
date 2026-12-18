/* SCR-OFF-001 – Danh sách hồ sơ (DD-SCR-OFF-001). */
import { Suspense } from "react";
import { ApplicationList } from "./ApplicationList";

export default function ApplicationsPage() {
  return (
    <Suspense fallback={<p className="text-gray-500">Đang tải...</p>}>
      <ApplicationList />
    </Suspense>
  );
}
