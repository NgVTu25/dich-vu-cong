/* Đăng xuất (API-CM-004): thu hồi token làm mới ở backend và xóa cookie; chưa đăng nhập vẫn trả 204. */
import { goiVoiTokenLamMoi } from "@/lib/backend";
import { busy, NO_STORE } from "@/lib/forward";
import { layPhien, rejectOrigin, xoaPhien } from "@/lib/session";

export async function POST(req: Request) {
  const rejected = rejectOrigin(req);
  if (rejected) return rejected;
  const { tokenLamMoi } = await layPhien();
  // Backend lỗi thì giữ cookie để người dùng bấm lại, không báo đã đăng xuất khi token vẫn dùng được.
  if (tokenLamMoi && !(await goiVoiTokenLamMoi("/api/xac-thuc/dang-xuat", tokenLamMoi)).ok) return busy(502);
  await xoaPhien();
  return new Response(null, { status: 204, headers: NO_STORE });
}
