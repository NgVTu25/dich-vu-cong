-- Tạm trú kê khai theo danh sách: kiểm tra người đại diện trước khi phê duyệt (F-OFF-005).
UPDATE THU_TUC
   SET ANH_XA_DIEN_SAN = jsonb_set(ANH_XA_DIEN_SAN, '{subjects,0,danhSach}',
           '{"idKey":"soDdcnDaiDien","hoTenKey":"hoTenDaiDien"}'),
       NGAY_SUA = now(), NGUOI_SUA = '251443e3-c1c9-439a-9581-b21f6bfdaf10'
 WHERE MA_THU_TUC = 'TAM_TRU' AND ANH_XA_DIEN_SAN #>> '{subjects,0,self}' = 'true';

-- CONG_DAN.SO_CCCD có đúng 12 số, nên biểu mẫu nhận 9-11 số tạo ra hồ sơ không bao giờ duyệt được.
-- Lưu thành phiên bản biểu mẫu mới (F-OFF-011): lưu trữ bản đang dùng, đổi mẫu, rồi thêm bản mới.
UPDATE BIEU_MAU_THU_TUC
   SET TRANG_THAI = 'ARCHIVED', NGAY_SUA = now(), NGUOI_SUA = '251443e3-c1c9-439a-9581-b21f6bfdaf10'
 WHERE TRANG_THAI = 'ACTIVE'
   AND ID_THU_TUC IN (SELECT ID FROM THU_TUC WHERE BIEU_MAU_JSON::text LIKE '%^[0-9]{9,12}$%');

UPDATE THU_TUC t
   SET BIEU_MAU_JSON = replace(replace(t.BIEU_MAU_JSON::text, '^[0-9]{9,12}$', '^[0-9]{12}$'),
           '9 đến 12 chữ số', '12 chữ số')::jsonb,
       PHIEN_BAN = (SELECT max(b.PHIEN_BAN) + 1 FROM BIEU_MAU_THU_TUC b WHERE b.ID_THU_TUC = t.ID),
       NGAY_SUA = now(), NGUOI_SUA = '251443e3-c1c9-439a-9581-b21f6bfdaf10'
 WHERE t.BIEU_MAU_JSON::text LIKE '%^[0-9]{9,12}$%';

INSERT INTO BIEU_MAU_THU_TUC (ID, ID_THU_TUC, PHIEN_BAN, TRANG_THAI, BIEU_MAU_JSON, NGUOI_TAO, NGUOI_SUA)
SELECT gen_random_uuid(), t.ID, t.PHIEN_BAN, 'ACTIVE', t.BIEU_MAU_JSON, t.NGUOI_SUA, t.NGUOI_SUA
  FROM THU_TUC t
 WHERE NOT EXISTS (SELECT 1 FROM BIEU_MAU_THU_TUC b WHERE b.ID_THU_TUC = t.ID AND b.TRANG_THAI = 'ACTIVE');
