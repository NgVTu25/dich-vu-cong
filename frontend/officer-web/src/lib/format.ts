/* Định dạng ngày và ngày giờ theo múi giờ Việt Nam (Asia/Ho_Chi_Minh, dd/MM/yyyy HH:mm). */
const VN_PARTS = new Intl.DateTimeFormat("en-GB", {
  timeZone: "Asia/Ho_Chi_Minh",
  day: "2-digit",
  month: "2-digit",
  year: "numeric",
  hour: "2-digit",
  minute: "2-digit",
  second: "2-digit",
  hourCycle: "h23",
});

export function formatDate(isoDate: string | null | undefined): string {
  if (!isoDate) return "";
  const [y, m, d] = isoDate.slice(0, 10).split("-");
  return y && m && d ? `${d}/${m}/${y}` : isoDate;
}

export function formatDateTimeSeconds(instant: string | null | undefined): string {
  if (!instant) return "";
  const date = new Date(instant);
  if (Number.isNaN(date.getTime())) return "";
  const parts = Object.fromEntries(VN_PARTS.formatToParts(date).map((p) => [p.type, p.value]));
  return `${parts.day}/${parts.month}/${parts.year} ${parts.hour}:${parts.minute}:${parts.second}`;
}

export function formatDateTime(instant: string | null | undefined): string {
  return formatDateTimeSeconds(instant).slice(0, -3);
}

export function formatSize(bytes: number): string {
  const [giaTri, donVi] = bytes < 1024 * 1024 ? [bytes / 1024, "KB"] : [bytes / 1024 / 1024, "MB"];
  return `${giaTri.toLocaleString("vi-VN", { maximumFractionDigits: 1 })} ${donVi}`;
}

/** Hôm nay theo giờ Việt Nam, dạng yyyy-MM-dd để so sánh với ngày từ API. */
export function layHomNay(): string {
  return new Intl.DateTimeFormat("en-CA", { timeZone: "Asia/Ho_Chi_Minh" }).format(new Date());
}
