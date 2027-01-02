/* Ảnh đính kèm thu nhỏ, bấm để phóng to. Tải dạng Blob vì API cần Bearer token. */
"use client";

import { useEffect, useRef, useState } from "react";
import { layNoiDungTep } from "@/lib/ho-so";
import type { ThongTinTep } from "@/lib/types";

export function AnhXemTruoc({ idHoSo, tep }: { idHoSo: string | null; tep: ThongTinTep }) {
  const [url, setUrl] = useState<string | null>(null);
  const [loi, setLoi] = useState(false);
  const hopThoai = useRef<HTMLDialogElement>(null);

  useEffect(() => {
    let daHuy = false;
    let urlDaTao: string | undefined;
    (tep.tep ? Promise.resolve<Blob>(tep.tep) : layNoiDungTep(idHoSo!, tep.id))
      .then((noiDung) => {
        if (daHuy) return;
        urlDaTao = URL.createObjectURL(noiDung);
        setUrl(urlDaTao);
      })
      .catch(() => !daHuy && setLoi(true));
    return () => {
      daHuy = true;
      if (urlDaTao) URL.revokeObjectURL(urlDaTao);
    };
  }, [idHoSo, tep.id, tep.tep]);

  if (loi) return <p className="text-xs text-[#B91C1C]">Không tải được ảnh xem trước</p>;
  if (!url)
    return (
      <p role="status" className="text-xs">
        Đang tải ảnh...
      </p>
    );
  return (
    <>
      <button type="button" aria-label={`Phóng to ảnh ${tep.tenTep}`} onClick={() => hopThoai.current?.showModal()}>
        {/* eslint-disable-next-line @next/next/no-img-element */}
        <img src={url} alt={tep.tenTep} className="h-32 rounded border border-[#E2DCD0] bg-white object-contain" />
      </button>
      <dialog ref={hopThoai} aria-label={`Xem trước ${tep.tenTep}`} className="m-auto rounded p-4 backdrop:bg-black/75">
        {/* eslint-disable-next-line @next/next/no-img-element */}
        <img src={url} alt={tep.tenTep} className="max-h-[80vh] max-w-full object-contain" />
        <form method="dialog" className="mt-3 text-right">
          <button className="rounded border px-3 py-1.5 text-sm font-semibold">Đóng</button>
        </form>
      </dialog>
    </>
  );
}
