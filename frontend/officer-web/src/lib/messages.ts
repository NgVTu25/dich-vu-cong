/* Thông báo chuẩn dùng cho cổng nghiệp vụ cán bộ. */
const MESSAGES = {
  "MSG-E001": "Vui lòng nhập {0}.",
  "MSG-E002": "{0} không đúng định dạng.",
  "MSG-E004": "Mật khẩu xác nhận không khớp.",
  "MSG-E007": "{0} không được vượt quá {1} ký tự.",
  "MSG-E010": "Không tìm thấy {0}.",
  "MSG-E021": "Không thể phê duyệt do thông tin cơ bản không khớp dữ liệu dân cư: {0}.",
  "MSG-E027": "Bạn không có quyền sử dụng chức năng này.",
  "MSG-E031": "Đến ngày không được trước Từ ngày.",
  "MSG-E999": "Hệ thống đang bận, vui lòng thử lại sau.",
  "MSG-I004": "Không có dữ liệu dân cư của {0}.",
  "MSG-I008": "Đã tiếp nhận xử lý hồ sơ.",
  "MSG-I009": "Đã phê duyệt hồ sơ.",
  "MSG-I010": "Đã từ chối hồ sơ.",
  "MSG-I011": "Đã gửi yêu cầu bổ sung hồ sơ.",
  "MSG-I016": "Đã lưu phiên bản {0} (bản nháp).",
  "MSG-I017": "Đã kích hoạt phiên bản {0}.",
  "MSG-I020": "Đã xóa bản nháp {0}.",
  "MSG-I021": "Đã tạo tài khoản {0}.",
  "MSG-I022": "Đã khóa tài khoản {0}.",
  "MSG-I023": "Đã mở khóa tài khoản {0}.",
  "MSG-I024": "Đã đặt lại mật khẩu của tài khoản {0}.",
  "MSG-W005": "Khóa tài khoản {0}? Người này sẽ không đăng nhập được cho tới khi được mở khóa.",
  "MSG-W004": "Xóa bản nháp {0}? Không khôi phục được.",
  "MSG-W002": "Kích hoạt phiên bản {0}? Người dân sẽ kê khai theo biểu mẫu này ngay sau khi kích hoạt.",
  "MSG-W003": "Biểu mẫu có thay đổi chưa lưu. Bạn có chắc muốn rời trang?",
  "MSG-I006": "Đã duyệt tài khoản.",
  "MSG-I007": "Đã từ chối tài khoản.",
  "MSG-I019": "Mã tra cứu: {0}",
  "MSG-I014": "Đã cập nhật thông tin liên hệ.",
  "MSG-I015": "Đổi mật khẩu thành công. Vui lòng đăng nhập lại.",
  "MSG-E004": "Mật khẩu xác nhận không khớp.",
} as const;

export type MessageId = keyof typeof MESSAGES;

export function msg(id: MessageId, ...args: (string | number)[]): string {
  return MESSAGES[id].replace(/\{(\d+)\}/g, (_, i) => String(args[Number(i)] ?? ""));
}
