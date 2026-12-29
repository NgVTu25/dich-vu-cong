-- Khóa tạm tài khoản khi nhập sai mật khẩu liên tiếp; cả hai backend dùng chung bộ đếm này.
ALTER TABLE NGUOI_DUNG
    ADD COLUMN SO_LAN_DANG_NHAP_SAI INT NOT NULL DEFAULT 0,
    ADD COLUMN KHOA_DANG_NHAP_DEN TIMESTAMPTZ;
COMMENT ON COLUMN NGUOI_DUNG.SO_LAN_DANG_NHAP_SAI IS 'Số lần sai mật khẩu liên tiếp, về 0 khi nhập đúng';
COMMENT ON COLUMN NGUOI_DUNG.KHOA_DANG_NHAP_DEN IS 'Không cho đăng nhập trước thời điểm này; NULL là không khóa';
