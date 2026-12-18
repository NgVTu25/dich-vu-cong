/* Thông báo theo BD_DKTCTV.md › DSThongBao (MSG-ID → nội dung). Chỉ thêm mã đã có trong BD. */
const MESSAGES = {
  "MSG-E001": "Vui lòng nhập {0}.",
  "MSG-E002": "{0} không đúng định dạng.",
  "MSG-E003": "Mật khẩu phải từ 8 đến 72 ký tự, gồm chữ hoa, chữ thường và chữ số.",
  "MSG-E004": "Mật khẩu xác nhận không khớp.",
  "MSG-E007": "{0} không được vượt quá {1} ký tự.",
  "MSG-E021": "Không thể phê duyệt do thông tin cơ bản không khớp dữ liệu dân cư: {0}.",
  "MSG-E022": "Email đã được sử dụng bởi tài khoản khác.",
  "MSG-E023": "Mật khẩu hiện tại không đúng.",
  "MSG-E024": "Mật khẩu mới không được trùng mật khẩu hiện tại.",
  "MSG-E999": "Hệ thống đang bận, vui lòng thử lại sau.",
  "MSG-I004": "Không có dữ liệu dân cư của {0}.",
  "MSG-I006": "Đã duyệt tài khoản.",
  "MSG-I007": "Đã từ chối tài khoản.",
  "MSG-I008": "Đã tiếp nhận xử lý hồ sơ.",
  "MSG-I009": "Đã phê duyệt hồ sơ.",
  "MSG-I010": "Đã từ chối hồ sơ.",
  "MSG-I011": "Đã gửi yêu cầu bổ sung hồ sơ.",
  "MSG-I012": "Đã lọc {0} hồ sơ: tự động từ chối {1} hồ sơ không khớp thông tin cơ bản.",
  "MSG-I013": "Đã lọc {0} tài khoản: tự động từ chối {1} tài khoản không khớp thông tin cơ bản.",
  "MSG-I014": "Đã cập nhật thông tin cá nhân.",
  "MSG-I015": "Đổi mật khẩu thành công. Vui lòng đăng nhập lại.",
} as const;

export type MessageId = keyof typeof MESSAGES;

export function msg(id: MessageId, ...args: (string | number)[]): string {
  return MESSAGES[id].replace(/\{(\d+)\}/g, (_, i) => String(args[Number(i)] ?? ""));
}
