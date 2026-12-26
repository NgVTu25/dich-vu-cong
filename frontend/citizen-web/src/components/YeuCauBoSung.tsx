/* Nội dung cán bộ yêu cầu bổ sung ở lần gần nhất. */
import type { HoSoChiTiet } from "@/lib/types";

export function YeuCauBoSung({ hoSo, children }: { hoSo: HoSoChiTiet; children?: React.ReactNode }) {
  const yeuCau = hoSo.lichSu.findLast((s) => s.thaoTac === "REQUEST_SUPPLEMENT");
  return (
    <section
      data-testid="supplement-request"
      className="space-y-2 rounded border border-[#FED7AA] border-l-4 border-l-[#9A3412] bg-[#FFF7ED] px-4 py-3 text-sm text-[#7C2D12]"
    >
      <h2 className="font-bold">Cán bộ yêu cầu bổ sung</h2>
      <p className="whitespace-pre-wrap">{yeuCau?.ghiChu}</p>
      {children}
    </section>
  );
}
