-- TBL-005: ngày nghỉ lễ năm 2027 (QA-23). Thứ bảy, chủ nhật đã được loại khi tính hạn nên chỉ cần ngày trong tuần.
-- Nguồn: Bộ Luật Lao động 2019 Điều 112; Thông báo 11483/TB-BNV (Tết, Quốc khánh); Nghị quyết 28/2026/QH16 (24/11).
-- Năm 2028 phải thêm migration mới.
INSERT INTO NGAY_NGHI_LE (NGAY_NGHI, TEN_NGAY_NGHI, NGUOI_TAO, NGUOI_SUA)
SELECT ngay::date, ten, '251443e3-c1c9-439a-9581-b21f6bfdaf10', '251443e3-c1c9-439a-9581-b21f6bfdaf10'
  FROM (VALUES
    ('2027-01-01', 'Tết Dương lịch'),
    ('2027-02-04', 'Tết Nguyên đán'),
    ('2027-02-05', 'Tết Nguyên đán'),
    ('2027-02-08', 'Tết Nguyên đán'),
    ('2027-02-09', 'Tết Nguyên đán'),
    ('2027-02-10', 'Tết Nguyên đán'),
    ('2027-04-16', 'Giỗ Tổ Hùng Vương'),
    ('2027-04-30', 'Ngày Chiến thắng'),
    ('2027-05-03', 'Nghỉ bù ngày Quốc tế Lao động'),
    ('2027-09-02', 'Quốc khánh'),
    ('2027-09-03', 'Quốc khánh'),
    ('2027-11-24', 'Ngày Văn hóa Việt Nam')
  ) AS nghi (ngay, ten);
