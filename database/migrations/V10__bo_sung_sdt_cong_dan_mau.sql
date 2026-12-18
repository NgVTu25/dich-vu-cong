-- Bổ sung số điện thoại cho 5 công dân mẫu trong CONG_DAN (khớp với NGUOI_DUNG ở V8)
-- để kiểm tra thông tin cơ bản (CCCD, họ tên, số điện thoại) khi phê duyệt / tự động từ chối.

UPDATE CONG_DAN
   SET SO_DIEN_THOAI = CASE SO_CCCD
           WHEN '001090000001' THEN '0912345601'
           WHEN '001090000002' THEN '0912345602'
           WHEN '001192000002' THEN '0912345603'
           WHEN '001065000005' THEN '0912345604'
           WHEN '001080000009' THEN '0912345605'
       END,
       NGAY_SUA = now(),
       NGUOI_SUA = '251443e3-c1c9-439a-9581-b21f6bfdaf10'
 WHERE SO_CCCD IN ('001090000001', '001090000002', '001192000002', '001065000005', '001080000009')
   AND SO_DIEN_THOAI IS NULL;
