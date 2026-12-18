/* SCR-OFF-005 – Duyệt tài khoản (DD-SCR-OFF-005). */
import { Suspense } from "react";
import { AccountReview } from "./AccountReview";

export default function AccountReviewPage({ params }: PageProps<"/tai-khoan/[id]">) {
  return (
    <Suspense fallback={<p className="text-gray-500">Đang tải...</p>}>
      <AccountReview params={params} />
    </Suspense>
  );
}
