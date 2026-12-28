/* Thông báo chuẩn dùng cho cổng nghiệp vụ cán bộ. */
const MESSAGES = {
  "MSG-E001": "Vui lòng nhập {0}.",
  "MSG-E002": "{0} không đúng định dạng.",
  "MSG-E007": "{0} không được vượt quá {1} ký tự.",
  "MSG-E027": "Bạn không có quyền sử dụng chức năng này.",
  "MSG-E031": "Đến ngày không được trước Từ ngày.",
  "MSG-E999": "Hệ thống đang bận, vui lòng thử lại sau.",
  "MSG-I004": "Không có dữ liệu dân cư của {0}.",
  "MSG-I008": "Đã tiếp nhận xử lý hồ sơ.",
  "MSG-I009": "Đã phê duyệt hồ sơ.",
  "MSG-I010": "Đã từ chối hồ sơ.",
  "MSG-I011": "Đã gửi yêu cầu bổ sung hồ sơ.",
  "MSG-I006": "Đã duyệt tài khoản.",
  "MSG-I007": "Đã từ chối tài khoản.",
  "MSG-I019": "Mã tra cứu: {0}",
} as const;

export type MessageId = keyof typeof MESSAGES;

export function msg(id: MessageId, ...args: (string | number)[]): string {
  return MESSAGES[id].replace(/\{(\d+)\}/g, (_, i) => String(args[Number(i)] ?? ""));
}
