/* Thông báo chuẩn dùng cho phân hệ người dân. */
const MESSAGES = {
  "MSG-E001": "Vui lòng nhập {0}.",
  "MSG-E002": "{0} không đúng định dạng.",
  "MSG-E003": "Mật khẩu phải từ 8 đến 72 ký tự, gồm chữ hoa, chữ thường và chữ số, không dùng chữ có dấu.",
  "MSG-E004": "Mật khẩu xác nhận không khớp.",
  "MSG-E007": "{0} không được vượt quá {1} ký tự.",
  "MSG-E008": "Vui lòng chọn {0}.",
  "MSG-E012": "Chỉ chấp nhận tệp {0}.",
  "MSG-E013": "Tệp không được vượt quá {0}.",
  "MSG-E052": "Tổng dung lượng tệp mỗi lần gửi không được vượt quá {0}.",
  "MSG-E009": "Không tải được danh sách {0}, vui lòng thử lại.",
  "MSG-E999": "Hệ thống đang bận, vui lòng thử lại sau.",
  "MSG-W001": "Tờ khai có thay đổi chưa lưu. Bạn có chắc muốn rời trang?",
  "MSG-E025": "Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại.",
  "MSG-E030": "Hồ sơ không ở trạng thái cần bổ sung.",
  "MSG-I002": "Nộp hồ sơ thành công. Mã hồ sơ: {0}. Hạn giải quyết: {1}.",
  "MSG-I003": "Đã lưu nháp hồ sơ.",
  "MSG-I018": "Nộp bổ sung hồ sơ thành công. Mã hồ sơ: {0}. Hạn giải quyết mới: {1}.",
  "MSG-I005": "Đăng ký thành công. Tài khoản sẽ được cán bộ duyệt trước khi đăng nhập.",
  "MSG-I019": "Mã tra cứu: {0}",
  "MSG-I014": "Đã cập nhật thông tin liên hệ.",
  "MSG-I015": "Đổi mật khẩu thành công. Vui lòng đăng nhập lại.",
} as const;

export type MessageId = keyof typeof MESSAGES;

export function msg(id: MessageId, ...args: (string | number)[]): string {
  return MESSAGES[id].replace(/\{(\d+)\}/g, (_, i) => String(args[Number(i)] ?? ""));
}
