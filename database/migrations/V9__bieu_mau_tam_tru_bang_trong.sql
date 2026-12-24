-- Hai bảng của TAM_TRU được để trống (DD-SCR-CIT-003 QA-04). Không có initEmpty, Form.io luôn giữ một dòng với các ô
-- bắt buộc nên người đăng ký một mình không nộp được. danhSachCongDanTamTru vẫn cần ít nhất một người.
UPDATE THU_TUC
   SET BIEU_MAU_JSON = replace(replace(BIEU_MAU_JSON::text,
           '"key": "thanhVienCungThayDoi"', '"key": "thanhVienCungThayDoi", "initEmpty": true'),
           '"key": "danhSachXinYKien"', '"key": "danhSachXinYKien", "initEmpty": true')::jsonb,
       PHIEN_BAN = PHIEN_BAN + 1, NGAY_SUA = now(), NGUOI_SUA = '251443e3-c1c9-439a-9581-b21f6bfdaf10'
 WHERE MA_THU_TUC = 'TAM_TRU';
