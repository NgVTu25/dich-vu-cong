/* SCR-OFF-004 – Tài khoản chờ duyệt (DD-SCR-OFF-004). */
import { Suspense } from "react";
import { AccountList } from "./AccountList";

export default function AccountsPage() {
  return (
    <Suspense fallback={<p className="text-gray-500">Đang tải...</p>}>
      <AccountList />
    </Suspense>
  );
}
