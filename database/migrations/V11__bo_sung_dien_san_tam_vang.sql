-- Bổ sung tự điền các trường cơ quan thực hiện và SĐT cho thủ tục Khai báo tạm vắng (TAM_VANG).
-- Các trường bổ sung đặt lock = false để công dân vẫn có thể chỉnh sửa hoặc bỏ trống số điện thoại.

UPDATE THU_TUC
   SET ANH_XA_DIEN_SAN = '
{"subjects":[
 {"name":"NGUOI_KHAI_BAO","label":"Người khai báo tạm vắng","idKey":"soDdcn","self":true,"source":"CONG_DAN",
  "fields":[
   {"key":"tinhThanhPho","label":"Tỉnh/Thành cơ quan thực hiện","source":"HO_GIA_DINH","householdType":"THUONG_TRU","column":"MA_TINH","type":"CODE","lock":false,"when":{"key":"loaiNoiCuTru","eq":"THUONG_TRU"}},
   {"key":"xaPhuongDacKhu","label":"Phường/Xã cơ quan thực hiện","source":"HO_GIA_DINH","householdType":"THUONG_TRU","column":"MA_XA","type":"CODE","lock":false,"when":{"key":"loaiNoiCuTru","eq":"THUONG_TRU"}},
   {"key":"tinhThanhPho","label":"Tỉnh/Thành cơ quan thực hiện","source":"HO_GIA_DINH","householdType":"TAM_TRU","column":"MA_TINH","type":"CODE","lock":false,"when":{"key":"loaiNoiCuTru","eq":"TAM_TRU"}},
   {"key":"xaPhuongDacKhu","label":"Phường/Xã cơ quan thực hiện","source":"HO_GIA_DINH","householdType":"TAM_TRU","column":"MA_XA","type":"CODE","lock":false,"when":{"key":"loaiNoiCuTru","eq":"TAM_TRU"}},
   {"key":"soDienThoaiCoQuan","label":"Số điện thoại","source":"NGUOI_DUNG","column":"SO_DIEN_THOAI","type":"CODE","lock":false},
   {"key":"soDdcn","label":"Số định danh cá nhân","column":"SO_CCCD","type":"CODE"},
   {"key":"hoTen","label":"Họ, chữ đệm và tên","column":"HO_TEN","type":"TEXT"},
   {"key":"ngaySinh","label":"Ngày, tháng, năm sinh","column":"NGAY_SINH","type":"DATE"},
   {"key":"gioiTinh","label":"Giới tính","column":"GIOI_TINH","type":"CODE"},
   {"key":"quocTich","label":"Quốc tịch","column":"QUOC_TICH","type":"TEXT"},
   {"key":"emailThongBao","label":"Email nhận thông báo","source":"NGUOI_DUNG","column":"EMAIL","type":"TEXT","lock":false},
   {"key":"emailKetQua","label":"Email nhận kết quả","source":"NGUOI_DUNG","column":"EMAIL","type":"TEXT","lock":false},
   {"key":"tinhCuTru","label":"Tỉnh/Thành nơi cư trú","source":"HO_GIA_DINH","householdType":"THUONG_TRU","column":"MA_TINH","type":"CODE","when":{"key":"loaiNoiCuTru","eq":"THUONG_TRU"}},
   {"key":"xaCuTru","label":"Phường/Xã nơi cư trú","source":"HO_GIA_DINH","householdType":"THUONG_TRU","column":"MA_XA","type":"CODE","when":{"key":"loaiNoiCuTru","eq":"THUONG_TRU"}},
   {"key":"diaChiCuTru","label":"Địa chỉ nơi cư trú","source":"HO_GIA_DINH","householdType":"THUONG_TRU","column":"DIA_CHI_CHI_TIET","type":"TEXT","when":{"key":"loaiNoiCuTru","eq":"THUONG_TRU"}},
   {"key":"tinhCuTru","label":"Tỉnh/Thành nơi cư trú","source":"HO_GIA_DINH","householdType":"TAM_TRU","column":"MA_TINH","type":"CODE","when":{"key":"loaiNoiCuTru","eq":"TAM_TRU"}},
   {"key":"xaCuTru","label":"Phường/Xã nơi cư trú","source":"HO_GIA_DINH","householdType":"TAM_TRU","column":"MA_XA","type":"CODE","when":{"key":"loaiNoiCuTru","eq":"TAM_TRU"}},
   {"key":"diaChiCuTru","label":"Địa chỉ nơi cư trú","source":"HO_GIA_DINH","householdType":"TAM_TRU","column":"DIA_CHI_CHI_TIET","type":"TEXT","when":{"key":"loaiNoiCuTru","eq":"TAM_TRU"}}]}]}'::jsonb,
       NGAY_SUA = now()
 WHERE MA_THU_TUC = 'TAM_VANG';
