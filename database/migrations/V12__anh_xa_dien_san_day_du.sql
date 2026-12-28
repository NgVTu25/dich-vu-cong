-- Ánh xạ điền sẵn tờ khai cho 3 thủ tục (F-CIT-009, DD-API-CIT-010 › QuyUocChung).
-- GPLX chưa điền phần giấy phép cũ và giấy khám sức khỏe vì chưa có bảng nguồn.
UPDATE THU_TUC t
   SET ANH_XA_DIEN_SAN = v.ANH_XA::jsonb, NGAY_SUA = now(), NGUOI_SUA = '251443e3-c1c9-439a-9581-b21f6bfdaf10'
  FROM (VALUES
    ('TAM_TRU', '{"subjects":[{"name":"NGUOI_DE_NGHI","label":"Người đề nghị","idKey":"soDinhDanh","self":true,"source":"CONG_DAN",
      "prefillWhen":{"key":"doiTuongKhai","eq":"CHINH_CHU"},"fields":[
      {"key":"soDinhDanh","label":"Số định danh cá nhân","column":"SO_CCCD","type":"CODE"},
      {"key":"hoTen","label":"Họ, chữ đệm và tên","column":"HO_TEN","type":"TEXT"},
      {"key":"ngaySinh","label":"Ngày, tháng, năm sinh","column":"NGAY_SINH","type":"DATE"},
      {"key":"gioiTinh","label":"Giới tính","column":"GIOI_TINH","type":"CODE"},
      {"key":"sdtLienHe","label":"SĐT liên hệ","source":"NGUOI_DUNG","column":"SO_DIEN_THOAI","type":"CODE","lock":false},
      {"key":"email","label":"Email","source":"NGUOI_DUNG","column":"EMAIL","type":"TEXT","lock":false}]}]}'),
    ('TAM_VANG', '{"subjects":[{"name":"NGUOI_KHAI_BAO","label":"Người khai báo tạm vắng","idKey":"soDdcn","self":true,"source":"CONG_DAN",
      "fields":[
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
      {"key":"diaChiCuTru","label":"Địa chỉ nơi cư trú","source":"HO_GIA_DINH","householdType":"TAM_TRU","column":"DIA_CHI_CHI_TIET","type":"TEXT","when":{"key":"loaiNoiCuTru","eq":"TAM_TRU"}}]}]}'),
    ('GPLX', '{"subjects":[{"name":"NGUOI_LAI_XE","label":"Người lái xe","idKey":"soCccd","self":true,"source":"CONG_DAN",
      "fields":[
      {"key":"soCccd","label":"Số CMND/CCCD","column":"SO_CCCD","type":"CODE"},
      {"key":"hoTen","label":"Họ và tên","column":"HO_TEN","type":"TEXT"},
      {"key":"ngaySinh","label":"Ngày sinh","column":"NGAY_SINH","type":"DATE"},
      {"key":"noiThuongTru","label":"Nơi thường trú","column":"DIA_CHI_THUONG_TRU_DAY_DU","type":"ADDRESS_TEXT"},
      {"key":"noiCuTru","label":"Nơi cư trú","column":"DIA_CHI_HIEN_TAI_DAY_DU","type":"ADDRESS_TEXT"},
      {"key":"hoTenLienHe","label":"Họ tên liên hệ","source":"NGUOI_DUNG","column":"HO_TEN","type":"TEXT","lock":false},
      {"key":"soDienThoaiLienHe","label":"Số điện thoại liên hệ","source":"NGUOI_DUNG","column":"SO_DIEN_THOAI","type":"CODE","lock":false},
      {"key":"thuDienTu","label":"Email liên hệ","source":"NGUOI_DUNG","column":"EMAIL","type":"TEXT","lock":false}]}]}')
  ) AS v (MA_THU_TUC, ANH_XA)
 WHERE t.MA_THU_TUC = v.MA_THU_TUC;

-- Bỏ các ô "Định dạng ngày sinh": ô ngày luôn nhập đủ dd/MM/yyyy nên chọn định dạng khác không có tác dụng.
-- Độ rộng của cột bị bỏ được cộng cho cột ngay sau nó (ô ngày sinh).
CREATE FUNCTION bo_o_dinh_dang(nut jsonb) RETURNS jsonb LANGUAGE plpgsql AS $$
DECLARE
    phanTu jsonb;
    ketQua jsonb := '[]';
    rongThua int := 0;
BEGIN
    IF jsonb_typeof(nut) = 'object' THEN
        RETURN (SELECT coalesce(jsonb_object_agg(k, bo_o_dinh_dang(v)), '{}') FROM jsonb_each(nut) AS e(k, v));
    ELSIF jsonb_typeof(nut) <> 'array' THEN
        RETURN nut;
    END IF;
    FOR phanTu IN SELECT * FROM jsonb_array_elements(nut) LOOP
        IF phanTu ->> 'key' LIKE 'dinhDang%' THEN
            CONTINUE;
        ELSIF phanTu ? 'width' AND jsonb_array_length(phanTu -> 'components') > 0 AND NOT EXISTS (
                SELECT 1 FROM jsonb_array_elements(phanTu -> 'components') c
                 WHERE coalesce(c ->> 'key', '') NOT LIKE 'dinhDang%') THEN
            rongThua := rongThua + (phanTu ->> 'width')::int;
            CONTINUE;
        END IF;
        IF rongThua > 0 AND phanTu ? 'width' THEN
            phanTu := jsonb_set(phanTu, '{width}', to_jsonb((phanTu ->> 'width')::int + rongThua));
            rongThua := 0;
        END IF;
        ketQua := ketQua || jsonb_build_array(bo_o_dinh_dang(phanTu));
    END LOOP;
    RETURN ketQua;
END $$;

UPDATE THU_TUC
   SET BIEU_MAU_JSON = bo_o_dinh_dang(BIEU_MAU_JSON::jsonb), PHIEN_BAN = PHIEN_BAN + 1,
       NGAY_SUA = now(), NGUOI_SUA = '251443e3-c1c9-439a-9581-b21f6bfdaf10'
 WHERE BIEU_MAU_JSON::text LIKE '%"dinhDang%';

DROP FUNCTION bo_o_dinh_dang(jsonb);
