/* Thành phần hồ sơ và tệp đính kèm của từng loại giấy tờ. */
import { AnhXemTruoc } from "@/components/AnhXemTruoc";
import { NhanGiayTo } from "@/components/NhanGiayTo";
import { formatSize } from "@/lib/format";
import { msg } from "@/lib/messages";
import type { GiayToYeuCau, ThongTinTep } from "@/lib/types";

const LOAI_TEP_MAC_DINH = ["pdf", "jpg", "jpeg", "png"];
// Các giới hạn dưới đây bằng của citizen-api, nơi kiểm tra thật.
const SO_TEP_TOI_DA = 5;
const DUNG_LUONG_TOI_DA_KB = 10 * 1024;
const TONG_DUNG_LUONG_TOI_DA = 25 * 1024 * 1024;

/** Kiểm tra tệp ngay khi chọn để không phải gửi cả hồ sơ mới biết tệp sai; trả câu báo lỗi hoặc null. */
export function kiemTraTepChon(giayTo: GiayToYeuCau, tep: File, dangChon: ThongTinTep[]): string | null {
  const loaiTep = giayTo.loaiTep ?? LOAI_TEP_MAC_DINH;
  if (!loaiTep.includes(tep.name.split(".").pop()!.toLowerCase()))
    return msg("MSG-E012", loaiTep.join(", ").toUpperCase());
  const { dungLuongToiDaKb } = giayTo;
  if (tep.size > (dungLuongToiDaKb ?? DUNG_LUONG_TOI_DA_KB) * 1024)
    return msg("MSG-E013", dungLuongToiDaKb ? `${dungLuongToiDaKb} KB` : "10 MB");
  const tong = dangChon.reduce((cong, t) => cong + t.dungLuong, tep.size);
  return tong > TONG_DUNG_LUONG_TOI_DA ? msg("MSG-E052", "25 MB") : null;
}

type Props = {
  giayToYeuCau: GiayToYeuCau[];
  tepDinhKem: ThongTinTep[];
  idHoSo: string | null;
  khoa?: boolean;
  loi?: Record<string, string>;
  /** Không truyền onTaiLen và onXoa thì danh sách chỉ đọc. */
  onTaiLen?: (maGiayTo: string, tep: File) => void;
  onXoa?: (tep: ThongTinTep) => void;
  onTaiVe: (tep: ThongTinTep) => void;
  /** Tệp của lần nộp trước: không xóa được, không tính vào giới hạn số tệp. */
  daNop?: (tep: ThongTinTep) => boolean;
};

export function DanhSachGiayTo({
  giayToYeuCau,
  tepDinhKem,
  idHoSo,
  khoa,
  loi = {},
  onTaiLen,
  onXoa,
  onTaiVe,
  daNop = () => false,
}: Props) {
  // Danh mục đổi sau khi đính kèm thì tệp có mã cũ vẫn phải xem và xóa được.
  const maDaBo = new Set(tepDinhKem.map((t) => t.maGiayTo));
  giayToYeuCau.forEach((g) => maDaBo.delete(g.maGiayTo));
  const danhSach: GiayToYeuCau[] = [
    ...giayToYeuCau,
    ...[...maDaBo].map((ma) => ({ maGiayTo: ma, tenGiayTo: ma, batBuoc: false, ghiChu: "không còn trong danh mục" })),
  ];
  if (danhSach.length === 0) {
    return <p className="gov-sheet px-4 py-3 text-sm text-[#57534E]">Thủ tục này không yêu cầu giấy tờ đính kèm.</p>;
  }
  return (
    <ul className="gov-sheet divide-y divide-[#E2DCD0]" data-testid="document-list">
      {danhSach.map((g) => {
        const loaiTep = g.loaiTep ?? LOAI_TEP_MAC_DINH;
        const tepCuaGiayTo = tepDinhKem.filter((t) => t.maGiayTo === g.maGiayTo);
        const daDu = tepCuaGiayTo.filter((t) => !daNop(t)).length >= SO_TEP_TOI_DA;
        return (
          <li key={g.maGiayTo} className="space-y-2.5 p-4 text-sm" data-testid={`doc-row-${g.maGiayTo}`}>
            <div className="flex flex-wrap items-start justify-between gap-3">
              <div className="flex-1">
                <span className="font-semibold">{g.tenGiayTo}</span> <NhanGiayTo giayTo={g} />
                {!maDaBo.has(g.maGiayTo) && (
                  <p className="mt-0.5 text-xs text-[#57534E]">
                    Định dạng {loaiTep.join(", ").toUpperCase()}, tối đa{" "}
                    {g.dungLuongToiDaKb ? `${g.dungLuongToiDaKb} KB` : "10 MB"} mỗi tệp, nhiều nhất {SO_TEP_TOI_DA} tệp
                  </p>
                )}
              </div>
              {onTaiLen && !maDaBo.has(g.maGiayTo) && (
                <label className="cursor-pointer rounded border border-[#A61C1C] px-3 py-1.5 text-xs font-semibold text-[#8B1515] focus-within:ring-2 focus-within:ring-[#A61C1C]/40 hover:bg-[#FAF5EF] has-disabled:pointer-events-none has-disabled:opacity-60">
                  {daDu ? `Đã đủ ${SO_TEP_TOI_DA} tệp` : "Chọn tệp"}
                  <input
                    type="file"
                    className="sr-only"
                    aria-label={`Chọn tệp ${g.tenGiayTo}`}
                    data-testid={`file-input-${g.maGiayTo}`}
                    accept={loaiTep.map((duoi) => `.${duoi}`).join(",")}
                    disabled={khoa || daDu}
                    onChange={(e) => {
                      const tep = e.target.files?.[0];
                      e.target.value = "";
                      if (tep) onTaiLen(g.maGiayTo, tep);
                    }}
                  />
                </label>
              )}
            </div>
            {!onTaiLen && tepCuaGiayTo.length === 0 && <p className="text-xs text-[#57534E]">Không có tệp</p>}
            {tepCuaGiayTo.map((t) => (
              <div key={t.id} className="space-y-2 rounded border border-[#E2DCD0] bg-[#FAF7F2] px-3 py-2 text-xs">
                <div className="flex items-center justify-between gap-2">
                  <span>
                    <button
                      type="button"
                      className="font-medium text-[#8B1515] hover:underline"
                      onClick={() => onTaiVe(t)}
                    >
                      {t.tenTep}
                    </button>{" "}
                    <span className="tabular-nums text-[#57534E]">({formatSize(t.dungLuong)})</span>
                  </span>
                  {onXoa && daNop(t) && <span className="text-[#57534E]">Đã nộp trước đó</span>}
                  {onXoa && !daNop(t) && (
                    <button
                      type="button"
                      disabled={khoa}
                      aria-label={`Xóa ${t.tenTep}`}
                      className="font-medium text-[#57534E] hover:text-[#A61C1C]"
                      onClick={() => onXoa(t)}
                    >
                      Xóa
                    </button>
                  )}
                </div>
                {(idHoSo || t.tep) && t.loaiTep.startsWith("image/") && <AnhXemTruoc idHoSo={idHoSo} tep={t} />}
              </div>
            ))}
            {loi[g.maGiayTo] && (
              <p role="alert" className="text-xs font-medium text-[#B91C1C]" data-testid={`doc-error-${g.maGiayTo}`}>
                {loi[g.maGiayTo]}
              </p>
            )}
          </li>
        );
      })}
    </ul>
  );
}
