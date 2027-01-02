/* Xem trước biểu mẫu như người dân thấy và nhập thử (SCR-OFF-008 mục 6, SCR-OFF-009). */
"use client";

import { useRef, useState } from "react";
import { BieuMauLazy } from "@/components/BieuMauLazy";
import { Button, Notice } from "@/components/ui";
import type { BieuMauJson } from "@/lib/types";

const TRONG = {};

export function XemTruocBieuMau({
  bieuMau,
  onDong,
  nhanDong = "Đóng",
}: {
  bieuMau: BieuMauJson;
  onDong: () => void;
  nhanDong?: string;
}) {
  const formio = useRef<{ submit: () => Promise<unknown> } | null>(null);
  // Giữ nguyên tham chiếu, nếu không <Form> dựng lại và mất dữ liệu đang nhập thử.
  const [ganFormio] = useState(() => (instance: { submit: () => Promise<unknown> }) => {
    formio.current = instance;
  });
  const [hopLe, setHopLe] = useState(false);

  async function kiemTraThu() {
    setHopLe(false);
    try {
      await formio.current?.submit();
      setHopLe(true);
    } catch {
      // Form.io tự hiện lỗi dưới từng trường.
    }
  }

  return (
    <section className="gov-sheet space-y-3 p-5" data-testid="xem-truoc">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <h2 className="font-official text-lg font-bold">Xem trước biểu mẫu</h2>
        <div className="flex gap-2">
          <Button type="button" onClick={kiemTraThu}>
            Kiểm tra thử
          </Button>
          <Button type="button" onClick={onDong}>
            {nhanDong}
          </Button>
        </div>
      </div>
      <BieuMauLazy bieuMau={bieuMau} duLieuToKhai={TRONG} nhapThu onSanSang={ganFormio} />
      {hopLe && <Notice>Dữ liệu nhập thử hợp lệ.</Notice>}
    </section>
  );
}
