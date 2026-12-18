/*
 * Danh mục đơn vị hành chính 2 cấp sau sáp nhập 2025 (ACT-06, provinces.open-api.vn v2). API-CM-001 / API-CM-002 –
 * trình duyệt gọi trực tiếp (CORS *), timeout 10 s.
 */
export const PROVINCES_API = "https://provinces.open-api.vn/api/v2";

export type Place = { code: number; name: string };

async function getJson<T>(url: string): Promise<T> {
  const res = await fetch(url, { signal: AbortSignal.timeout(10_000) });
  if (!res.ok) throw new Error(`HTTP ${res.status}`);
  return res.json();
}

const toPlace = ({ code, name }: Place): Place => ({ code, name });

export async function fetchProvinces(): Promise<Place[]> {
  return (await getJson<Place[]>(`${PROVINCES_API}/p/`)).map(toPlace);
}

export async function fetchWards(provinceCode: number): Promise<Place[]> {
  const p = await getJson<{ wards: Place[] }>(`${PROVINCES_API}/p/${provinceCode}?depth=2`);
  return p.wards.map(toPlace);
}
