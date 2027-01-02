/* Kéo thả, xem trước và lưu thành phiên bản mới (SCR-OFF-009). */
"use client";

import { useRouter, useSearchParams } from "next/navigation";
import { use, useCallback, useEffect, useRef, useState } from "react";
import { ChiAdmin } from "@/components/ChiAdmin";
import { TrinhThietKeLazy } from "@/components/TrinhThietKeLazy";
import { XemTruocBieuMau } from "@/components/XemTruocBieuMau";
import { Alert, Button } from "@/components/ui";
import { layDanhSachBieuMau, layPhienBan, luuPhienBan, thongBaoLoi } from "@/lib/bieu-mau";
import { msg } from "@/lib/messages";
import type { BieuMauJson } from "@/lib/types";

export function ThietKeBieuMau({ params }: { params: Promise<{ maThuTuc: string }> }) {
  const { maThuTuc } = use(params);
  return (
    <ChiAdmin giuKhiHetPhien>
      <NoiDung maThuTuc={maThuTuc} />
    </ChiAdmin>
  );
}

function NoiDung({ maThuTuc }: { maThuTuc: string }) {
  const router = useRouter();
  const tu = useSearchParams().get("tu");
  const [nguon, setNguon] = useState<{ tenThuTuc: string; bieuMau: BieuMauJson } | null>(null);
  const [loiTai, setLoiTai] = useState<string | null>(null);
  const [loiLuu, setLoiLuu] = useState<string | null>(null);
  const [daDoi, setDaDoi] = useState(false);
  const [dangGui, setDangGui] = useState(false);
  const [xemTruoc, setXemTruoc] = useState<BieuMauJson | null>(null);
  const hienTai = useRef<BieuMauJson | null>(null);
  const lanTai = useRef(0);

  const tai = useCallback(async () => {
    // Next giữ state của trang khi quay lại: xóa hết để trình thiết kế dựng lại từ dữ liệu mới.
    setNguon(null);
    setLoiTai(null);
    setLoiLuu(null);
    setDaDoi(false);
    setDangGui(false);
    setXemTruoc(null);
    const lanNay = ++lanTai.current;
    try {
      const thuTuc = (await layDanhSachBieuMau()).find((t) => t.maThuTuc === maThuTuc);
      if (lanNay !== lanTai.current) return;
      if (!thuTuc) return setLoiTai(msg("MSG-E010", "thủ tục"));
      // Lỗi tải phiên bản nguồn thì không mở trình thiết kế, để không lưu nhầm biểu mẫu trắng.
      const bieuMau = tu ? (await layPhienBan(maThuTuc, tu)).bieuMau : { display: "form", components: [] };
      // Phản hồi của lần tải cũ về muộn thì bỏ, để không lưu nhầm phiên bản khác.
      if (lanNay !== lanTai.current) return;
      hienTai.current = bieuMau;
      setNguon({ tenThuTuc: thuTuc.tenThuTuc, bieuMau });
    } catch (e) {
      if (lanNay === lanTai.current) setLoiTai(thongBaoLoi(e));
    }
  }, [maThuTuc, tu]);

  useEffect(() => {
    void Promise.resolve().then(tai);
  }, [tai]);

  useEffect(() => {
    if (!daDoi) return;
    // shortcut: chưa chặn nút Quay lại của trình duyệt, làm thêm khi Next.js có cách chặn chuyển trang chung.
    const hoiLai = (e: Event) => {
      const laLienKet = e.type === "click" && (e.target as Element).closest('a[href^="/"]:not([target])');
      if (e.type === "beforeunload" || (laLienKet && !window.confirm(msg("MSG-W003")))) e.preventDefault();
    };
    const suKien = ["click", "beforeunload"];
    suKien.forEach((ten) => window.addEventListener(ten, hoiLai, true));
    return () => suKien.forEach((ten) => window.removeEventListener(ten, hoiLai, true));
  }, [daDoi]);

  async function luu() {
    setDangGui(true);
    setLoiLuu(null);
    try {
      const { phienBan } = await luuPhienBan(maThuTuc, hienTai.current!);
      setDaDoi(false);
      router.push(`/bieu-mau?daLuu=${phienBan}`);
    } catch (e) {
      setLoiLuu(thongBaoLoi(e));
      setDangGui(false);
    }
  }

  function quayLai() {
    if (!daDoi || window.confirm(msg("MSG-W003"))) router.push("/bieu-mau");
  }

  return (
    <section className="space-y-4">
      <div className="gov-sheet flex flex-wrap items-center justify-between gap-3 border-t-[3px] border-t-[#16325C] px-5 py-4">
        <div>
          <h1 className="font-official text-2xl font-bold text-[#172030]">{nguon?.tenThuTuc ?? "Thiết kế biểu mẫu"}</h1>
          <p className="text-sm text-[#475569]">{tu ? `Chỉnh sửa từ phiên bản ${tu}` : "Biểu mẫu trắng"}</p>
        </div>
        <div className="flex flex-wrap gap-2">
          <Button type="button" onClick={quayLai}>
            Quay lại danh sách
          </Button>
          <Button
            type="button"
            disabled={!nguon || !!xemTruoc}
            onClick={() => setXemTruoc(structuredClone(hienTai.current!))}
          >
            Xem trước
          </Button>
          <Button type="button" disabled={!daDoi || dangGui} onClick={luu}>
            Lưu phiên bản mới
          </Button>
        </div>
      </div>

      {loiLuu && <Alert>{loiLuu}</Alert>}
      {loiTai && (
        <div className="space-y-2">
          <Alert>{loiTai}</Alert>
          <Button type="button" onClick={tai}>
            Thử lại
          </Button>
        </div>
      )}
      {!nguon && !loiTai && (
        <p role="status" className="gov-sheet p-5 text-sm">
          Đang tải...
        </p>
      )}
      {xemTruoc && <XemTruocBieuMau bieuMau={xemTruoc} nhanDong="Quay lại thiết kế" onDong={() => setXemTruoc(null)} />}
      {nguon && (
        // Chỉ ẩn khi xem trước: gỡ khỏi trang thì mất phần đang kéo thả.
        <div className={`gov-sheet p-4 ${xemTruoc ? "hidden" : ""}`}>
          <TrinhThietKeLazy
            bieuMauBanDau={nguon.bieuMau}
            onDoi={(bieuMau, doi) => {
              hienTai.current = bieuMau;
              setDaDoi(doi);
            }}
          />
        </div>
      )}
    </section>
  );
}
