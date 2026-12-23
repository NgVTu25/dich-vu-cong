-- Đổi khóa JSON của GIAY_TO_YEU_CAU sang tiếng Việt (QA-56); API trả nguyên cột này cho giao diện.
UPDATE THU_TUC
   SET GIAY_TO_YEU_CAU = (
           SELECT jsonb_agg(jsonb_strip_nulls(jsonb_build_object(
                      'maGiayTo', gt -> 'code', 'tenGiayTo', gt -> 'name', 'batBuoc', gt -> 'required',
                      'ghiChu', gt -> 'note', 'loaiTep', gt -> 'fileTypes', 'dungLuongToiDaKb', gt -> 'maxSizeKb')) ORDER BY thu_tu)
             FROM jsonb_array_elements(GIAY_TO_YEU_CAU) WITH ORDINALITY AS ds(gt, thu_tu)),
       NGAY_SUA = now(), NGUOI_SUA = '251443e3-c1c9-439a-9581-b21f6bfdaf10'
 WHERE GIAY_TO_YEU_CAU <> '[]'::jsonb;
