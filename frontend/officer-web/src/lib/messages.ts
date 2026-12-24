/* Thông báo chuẩn dùng cho cổng nghiệp vụ cán bộ. */
const MESSAGES = {
  "MSG-E001": "Vui lòng nhập {0}.",
  "MSG-E007": "{0} không được vượt quá {1} ký tự.",
  "MSG-E013": "Tệp không được vượt quá {0}.",
  "MSG-E999": "Hệ thống đang bận, vui lòng thử lại sau.",
  "MSG-I004": "Không có dữ liệu dân cư của {0}.",
  "MSG-I006": "Đã duyệt tài khoản.",
  "MSG-I007": "Đã từ chối tài khoản.",
} as const;

export type MessageId = keyof typeof MESSAGES;

export function msg(id: MessageId, ...args: (string | number)[]): string {
  return MESSAGES[id].replace(/\{(\d+)\}/g, (_, i) => String(args[Number(i)] ?? ""));
}
