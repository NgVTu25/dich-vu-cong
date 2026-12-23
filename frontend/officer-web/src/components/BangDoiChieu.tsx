/* Bảng tổng hợp và chi tiết kết quả đối chiếu thông tin với dữ liệu dân cư. */
import type { KetQuaDoiChieu, MucDoiChieu, TongHopDoiChieu } from "@/lib/types";

const HIEN_THI_KET_QUA: Record<KetQuaDoiChieu, { label: string; row: string; badge: string }> = {
  MATCH: { label: "Khớp", row: "", badge: "font-semibold text-[#166534]" },
  MISMATCH: { label: "Lệch", row: "bg-[#FEF2F2]", badge: "font-semibold text-[#B91C1C]" },
  EMPTY: { label: "Không khai", row: "", badge: "text-[#475569]" },
  NOT_FOUND: { label: "Không có dữ liệu", row: "bg-[#FEFCE8]", badge: "font-medium text-[#92400E]" },
};

export function DongTongHop({ tongHop }: { tongHop: TongHopDoiChieu }) {
  return (
    <p
      className="rounded border border-[#D8E0EA] bg-[#F8FAFC] px-3.5 py-2 text-sm font-medium text-[#172030] tabular-nums"
      data-testid="verification-summary"
    >
      Khớp {tongHop.khop} · Lệch {tongHop.lech} · Không khai {tongHop.rong} · Không có dữ liệu {tongHop.khongCoDuLieu}
    </p>
  );
}

export function BangDoiChieu({ mucDoiChieu }: { mucDoiChieu: MucDoiChieu[] }) {
  return (
    <div className="overflow-x-auto rounded border border-[#D8E0EA] bg-white">
      <table className="w-full text-sm" data-testid="verification-table">
        <thead className="border-b border-[#D8E0EA] bg-[#F1F5F9] text-left text-xs font-bold uppercase tracking-wide text-[#475569]">
          <tr>
            <th className="px-3 py-2">Trường</th>
            <th className="px-3 py-2">Trên tờ khai</th>
            <th className="px-3 py-2">Dữ liệu dân cư</th>
            <th className="px-3 py-2">Kết quả</th>
          </tr>
        </thead>
        <tbody className="divide-y divide-[#D8E0EA]">
          {mucDoiChieu.length === 0 ? (
            <tr>
              <td colSpan={4} className="px-3 py-3 text-center text-[#475569]">
                Không có mục đối chiếu.
              </td>
            </tr>
          ) : (
            mucDoiChieu.map((muc) => (
              <tr
                key={`${muc.doiTuong}.${muc.khoa}`}
                className={HIEN_THI_KET_QUA[muc.ketQua].row}
                data-testid="verification-row"
                data-result={muc.ketQua}
              >
                <td className="px-3 py-2 font-medium text-[#172030]">{muc.nhan}</td>
                <td className="px-3 py-2 text-[#172030]">{muc.giaTriKhai ?? "—"}</td>
                <td className="px-3 py-2 text-[#172030]">{muc.giaTriDanCu ?? "—"}</td>
                <td className={`px-3 py-2 whitespace-nowrap ${HIEN_THI_KET_QUA[muc.ketQua].badge}`}>
                  {HIEN_THI_KET_QUA[muc.ketQua].label}
                </td>
              </tr>
            ))
          )}
        </tbody>
      </table>
    </div>
  );
}
