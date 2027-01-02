/* Hỏi lại trước khi rời tờ khai còn thay đổi chưa lưu. */
import { useEffect, type RefObject } from "react";
import type { BieuMauFormio } from "@/components/BieuMauLazy";
import { msg } from "./messages";

export function useCanhBaoRoiTrang(
  bat: boolean,
  coThayDoiKhac: boolean, // ghi chú bổ sung, hoặc tệp đã chọn mà chưa gửi
  formio: RefObject<BieuMauFormio | null>,
  banDaLuu: RefObject<string | undefined>,
) {
  // Rời trang là xóa tờ khai, nên hỏi lại khi còn thay đổi chưa lưu.
  // shortcut: chưa chặn nút Quay lại và Đăng xuất, làm thêm khi Next.js có cách chặn chuyển trang chung.
  useEffect(() => {
    if (!bat) return;
    const hoiLai = (e: Event) => {
      if (!coThayDoiKhac && JSON.stringify(formio.current?.submission.data) === banDaLuu.current) return;
      const laLienKet = e.type === "click" && (e.target as Element).closest('a[href^="/"]:not([target])');
      if (e.type === "beforeunload" || (laLienKet && !window.confirm(msg("MSG-W001")))) e.preventDefault();
    };
    const suKien = ["click", "beforeunload"];
    suKien.forEach((ten) => window.addEventListener(ten, hoiLai, true));
    return () => suKien.forEach((ten) => window.removeEventListener(ten, hoiLai, true));
  }, [bat, coThayDoiKhac, formio, banDaLuu]);
}
