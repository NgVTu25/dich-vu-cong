/* Thông báo chuẩn dùng cho cổng nghiệp vụ cán bộ. */
const MESSAGES = {
  "MSG-E999": "Hệ thống đang bận, vui lòng thử lại sau.",
  "MSG-I004": "Không có dữ liệu dân cư của {0}.",
} as const;

export type MessageId = keyof typeof MESSAGES;

export function msg(id: MessageId, ...args: (string | number)[]): string {
  return MESSAGES[id].replace(/\{(\d+)\}/g, (_, i) => String(args[Number(i)] ?? ""));
}
