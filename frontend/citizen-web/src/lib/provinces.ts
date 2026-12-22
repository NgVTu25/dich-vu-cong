/* Danh mục đơn vị hành chính 2 cấp (provinces.open-api.vn v2) qua máy chủ Next.js (src/app/provinces), timeout 10 s. */
export type Place = { code: number; name: string };

async function getJson<T>(url: string): Promise<T> {
  const res = await fetch(url, { signal: AbortSignal.timeout(10_000) });
  if (!res.ok) throw new Error(`HTTP ${res.status}`);
  return res.json();
}

const toPlace = ({ code, name }: Place): Place => ({ code, name });

export async function fetchProvinces(): Promise<Place[]> {
  return (await getJson<Place[]>("/provinces/p")).map(toPlace);
}

export async function fetchWards(provinceCode: number): Promise<Place[]> {
  const p = await getJson<{ wards: Place[] }>(`/provinces/p/${provinceCode}?depth=2`);
  return p.wards.map(toPlace);
}
