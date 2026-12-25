-- Trường CCCD, họ tên, SĐT trên tờ khai để so với CONG_DAN trước khi phê duyệt (F-OFF-005, QA-50). Cấu trúc: DD-API-CIT-010.
-- TAM_VANG không có SĐT cá nhân (soDienThoaiCoQuan là số của cơ quan).
UPDATE THU_TUC t
   SET ANH_XA_DIEN_SAN = v.ANH_XA::jsonb, NGAY_SUA = now(), NGUOI_SUA = '251443e3-c1c9-439a-9581-b21f6bfdaf10'
  FROM (VALUES
    ('TAM_TRU', '{"subjects":[{"name":"NGUOI_DE_NGHI","label":"Người đề nghị","idKey":"soDinhDanh","self":true,"source":"CONG_DAN",
      "prefillWhen":{"key":"doiTuongKhai","eq":"CHINH_CHU"},"fields":[
      {"key":"soDinhDanh","label":"Số định danh cá nhân","column":"SO_CCCD","type":"CODE"},
      {"key":"hoTen","label":"Họ, chữ đệm và tên","column":"HO_TEN","type":"TEXT"},
      {"key":"sdtLienHe","label":"SĐT liên hệ","source":"NGUOI_DUNG","column":"SO_DIEN_THOAI","type":"CODE","lock":false}]}]}'),
    ('TAM_VANG', '{"subjects":[{"name":"NGUOI_KHAI_BAO","label":"Người khai báo tạm vắng","idKey":"soDdcn","self":true,"source":"CONG_DAN",
      "fields":[
      {"key":"soDdcn","label":"Số định danh cá nhân","column":"SO_CCCD","type":"CODE"},
      {"key":"hoTen","label":"Họ, chữ đệm và tên","column":"HO_TEN","type":"TEXT"}]}]}'),
    ('GPLX', '{"subjects":[{"name":"NGUOI_LAI_XE","label":"Người lái xe","idKey":"soCccd","self":true,"source":"CONG_DAN",
      "fields":[
      {"key":"soCccd","label":"Số CMND/CCCD","column":"SO_CCCD","type":"CODE"},
      {"key":"hoTen","label":"Họ và tên","column":"HO_TEN","type":"TEXT"},
      {"key":"soDienThoaiLienHe","label":"Số điện thoại liên hệ","source":"NGUOI_DUNG","column":"SO_DIEN_THOAI","type":"CODE","lock":false}]}]}')
  ) AS v (MA_THU_TUC, ANH_XA)
 WHERE t.MA_THU_TUC = v.MA_THU_TUC;
