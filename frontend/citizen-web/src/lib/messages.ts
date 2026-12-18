/* Thông báo theo BD_DKTCTV.md › DSThongBao (MSG-ID → nội dung). Chỉ thêm mã đã có trong BD. */
const MESSAGES = {
  "MSG-E001": "Vui lòng nhập {0}.",
  "MSG-E002": "{0} không đúng định dạng.",
  "MSG-E003": "Mật khẩu phải từ 8 đến 72 ký tự, gồm chữ hoa, chữ thường và chữ số.",
  "MSG-E004": "Mật khẩu xác nhận không khớp.",
  "MSG-E007": "{0} không được vượt quá {1} ký tự.",
  "MSG-E008": "Vui lòng chọn {0}.",
  "MSG-E009": "Không tải được danh sách {0}, vui lòng thử lại.",
  "MSG-E010": "Không tìm thấy {0}.",
  "MSG-E011": "Hồ sơ không ở trạng thái cho phép thao tác này.",
  "MSG-E012": "Chỉ chấp nhận tệp {0}.",
  "MSG-E013": "Tệp không được vượt quá {0}.",
  "MSG-E014": "Thành phần hồ sơ không thuộc thủ tục này.",
  "MSG-E015": "Hồ sơ còn thiếu giấy tờ bắt buộc.",
  "MSG-E016": "Vui lòng đính kèm {0}.",
  "MSG-E999": "Hệ thống đang bận, vui lòng thử lại sau.",
  "MSG-I002": "Nộp hồ sơ thành công. Mã hồ sơ: {0}. Hạn giải quyết: {1}.",
  "MSG-I003": "Đã lưu nháp hồ sơ.",
  "MSG-I005": "Đăng ký thành công. Tài khoản sẽ được cán bộ duyệt trước khi đăng nhập.",
  "MSG-E022": "Email đã được sử dụng bởi tài khoản khác.",
  "MSG-E023": "Mật khẩu hiện tại không đúng.",
  "MSG-E024": "Mật khẩu mới không được trùng mật khẩu hiện tại.",
  "MSG-I014": "Đã cập nhật thông tin cá nhân.",
  "MSG-I015": "Đổi mật khẩu thành công. Vui lòng đăng nhập lại.",
} as const;

export type MessageId = keyof typeof MESSAGES;

export function msg(id: MessageId, ...args: (string | number)[]): string {
  return MESSAGES[id].replace(/\{(\d+)\}/g, (_, i) => String(args[Number(i)] ?? ""));
}
