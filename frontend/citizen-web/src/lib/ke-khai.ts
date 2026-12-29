/* Dữ liệu cần có trước khi mở tờ khai (SCR-CIT-003, SCR-CIT-009). */
import { api } from "./api";
import type { TruongDienSan } from "./dien-san";
import { layHoSo, timHoSoNhap } from "./ho-so";
import type { HoSoChiTiet, ThuTucChiTiet } from "./types";

export type BanDau = {
  thuTuc: Pick<ThuTucChiTiet, "tenThuTuc" | "giayToYeuCau" | "bieuMau" | "phienBanBieuMau">;
  nhap: HoSoChiTiet | null;
  truongDienSan: TruongDienSan[];
};

/** Không lấy được dữ liệu điền sẵn (hoặc thủ tục đã ngừng áp dụng) thì người dân tự nhập. */
const taiDienSan = (maThuTuc: string) =>
  api<{ truong: TruongDienSan[] }>(`/api/du-lieu-dan-cu/toi/dien-san?maThuTuc=${encodeURIComponent(maThuTuc)}`)
    .then((ketQua) => ketQua.truong)
    .catch(() => []);

/** Không gọi API thủ tục khi bổ sung, vì thủ tục có thể đã ngừng áp dụng. */
export async function taiBanDau(maThuTuc: string | undefined, idBoSung: string | undefined): Promise<BanDau> {
  if (idBoSung) {
    const hoSo = await layHoSo(idBoSung);
    return { thuTuc: hoSo, nhap: hoSo, truongDienSan: await taiDienSan(hoSo.maThuTuc) };
  }
  const [thuTuc, nhap, truongDienSan] = await Promise.all([
    api<ThuTucChiTiet>(`/api/thu-tuc/${encodeURIComponent(maThuTuc!)}`),
    timHoSoNhap(maThuTuc!),
    taiDienSan(maThuTuc!),
  ]);
  return { thuTuc, nhap, truongDienSan };
}
