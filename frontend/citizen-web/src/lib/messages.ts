/* Thông báo chuẩn dùng cho đăng ký và đăng nhập công dân. */
const MESSAGES = {
  "MSG-E001": "Vui lòng nhập {0}.",
  "MSG-E002": "{0} không đúng định dạng.",
  "MSG-E003": "Mật khẩu phải có ít nhất 8 ký tự, tối đa 72 ký tự (chữ có dấu tính 2–3 ký tự), gồm chữ hoa, chữ thường và chữ số.",
  "MSG-E004": "Mật khẩu xác nhận không khớp.",
  "MSG-E007": "{0} không được vượt quá {1} ký tự.",
  "MSG-E008": "Vui lòng chọn {0}.",
  "MSG-E009": "Không tải được danh sách {0}, vui lòng thử lại.",
  "MSG-E999": "Hệ thống đang bận, vui lòng thử lại sau.",
  "MSG-I005": "Đăng ký thành công. Tài khoản sẽ được cán bộ duyệt trước khi đăng nhập.",
} as const;

export type MessageId = keyof typeof MESSAGES;

export function msg(id: MessageId, ...args: (string | number)[]): string {
  return MESSAGES[id].replace(/\{(\d+)\}/g, (_, i) => String(args[Number(i)] ?? ""));
}
