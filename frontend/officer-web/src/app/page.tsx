/* Trang chủ phân hệ cán bộ: chuyển tới danh sách hồ sơ (DD-SCR-OFF-001 "Được gọi bởi"). */
import { redirect } from "next/navigation";

export default function HomePage() {
  redirect("/ho-so");
}
