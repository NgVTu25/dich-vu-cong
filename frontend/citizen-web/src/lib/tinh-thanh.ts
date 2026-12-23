/* Danh mục đơn vị hành chính 2 cấp (provinces.open-api.vn v2) qua máy chủ Next.js (src/app/tinh-thanh), timeout 10 s. */
export type DonViHanhChinh = { code: number; name: string };

async function getJson<T>(url: string): Promise<T> {
  const res = await fetch(url, { signal: AbortSignal.timeout(10_000) });
  if (!res.ok) throw new Error(`HTTP ${res.status}`);
  return res.json();
}

const toiGian = ({ code, name }: DonViHanhChinh): DonViHanhChinh => ({ code, name });

export async function layDanhSachTinh(): Promise<DonViHanhChinh[]> {
  return (await getJson<DonViHanhChinh[]>("/tinh-thanh")).map(toiGian);
}

export async function layDanhSachXa(maTinh: number): Promise<DonViHanhChinh[]> {
  const tinh = await getJson<{ wards: DonViHanhChinh[] }>(`/tinh-thanh/${maTinh}`);
  return tinh.wards.map(toiGian);
}
