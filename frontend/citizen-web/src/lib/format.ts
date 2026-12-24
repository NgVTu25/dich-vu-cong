/* Định dạng ngày và dung lượng tệp. Ngày không có giờ được xử lý dạng chuỗi để tránh lệch múi giờ. */
export function formatDate(isoDate: string | null | undefined): string {
  if (!isoDate) return "";
  const [y, m, d] = isoDate.slice(0, 10).split("-");
  return `${d}/${m}/${y}`;
}

export function formatSize(bytes: number): string {
  const [giaTri, donVi] = bytes < 1024 * 1024 ? [bytes / 1024, "KB"] : [bytes / 1024 / 1024, "MB"];
  return `${giaTri.toLocaleString("vi-VN", { maximumFractionDigits: 1 })} ${donVi}`;
}
