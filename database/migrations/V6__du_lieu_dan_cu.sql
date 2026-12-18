-- BD_DKTCTV v0.8 – dữ liệu dân cư (F-CIT-009, F-OFF-013): TBL-007 citizen_registry, TBL-008 prefill_mapping + audit.
-- Đặc tả: DD-API-CIT-010 › QuyUocChung mục 5, 6. Không tạo FK từ users.citizen_id (QA-36).

CREATE TABLE citizen_registry (
    citizen_id                VARCHAR(12)  PRIMARY KEY CHECK (citizen_id ~ '^[0-9]{12}$'),
    full_name                 VARCHAR(150) NOT NULL,
    date_of_birth             DATE         NOT NULL,
    gender                    VARCHAR(10)  NOT NULL CHECK (gender IN ('NAM', 'NU', 'KHAC')),
    nationality               VARCHAR(100) NOT NULL DEFAULT 'Việt Nam',
    ethnicity                 VARCHAR(50),
    place_of_origin           VARCHAR(255),
    permanent_province_code   INT,
    permanent_province_name   VARCHAR(100),
    permanent_ward_code       INT,
    permanent_ward_name       VARCHAR(100),
    permanent_address_detail  VARCHAR(255),
    current_province_code     INT,
    current_province_name     VARCHAR(100),
    current_ward_code         INT,
    current_ward_name         VARCHAR(100),
    current_address_detail    VARCHAR(255),
    id_issue_date             DATE,
    id_issue_place            VARCHAR(255),
    household_head_citizen_id VARCHAR(12)  REFERENCES citizen_registry (citizen_id),
    relation_to_head          VARCHAR(20)  CHECK (relation_to_head IN ('CHU_HO', 'VO_CHONG', 'CON', 'BO_ME', 'KHAC')),
    phone                     VARCHAR(20),
    email                     VARCHAR(150),
    created_at                TIMESTAMPTZ  NOT NULL DEFAULT now(),
    created_by                UUID         NOT NULL,
    updated_at                TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_by                UUID         NOT NULL
);
CREATE INDEX idx_registry_household_head ON citizen_registry (household_head_citizen_id);

-- TBL-008 procedures: ánh xạ điền sẵn/đối chiếu + cột audit còn thiếu ------------------------------
ALTER TABLE procedures
    ADD COLUMN prefill_mapping JSONB,
    ADD COLUMN created_at      TIMESTAMPTZ,
    ADD COLUMN created_by      UUID,
    ADD COLUMN updated_by      UUID;
UPDATE procedures
   SET created_at = updated_at,
       created_by = '251443e3-c1c9-439a-9581-b21f6bfdaf10',
       updated_by = '251443e3-c1c9-439a-9581-b21f6bfdaf10';
ALTER TABLE procedures
    ALTER COLUMN created_at SET NOT NULL,
    ALTER COLUMN created_at SET DEFAULT now(),
    ALTER COLUMN created_by SET NOT NULL,
    ALTER COLUMN updated_by SET NOT NULL;

UPDATE procedures SET prefill_mapping = '
{"subjects":[
 {"name":"NGUOI_DE_NGHI","label":"Người đề nghị","idKey":"soDinhDanh","self":true,
  "prefillWhen":{"key":"doiTuongKhai","eq":"CHINH_CHU"},
  "fields":[
   {"key":"soDinhDanh","label":"Số định danh cá nhân","column":"citizen_id","type":"CODE"},
   {"key":"hoTen","label":"Họ, chữ đệm và tên","column":"full_name","type":"TEXT"},
   {"key":"ngaySinh","label":"Ngày, tháng, năm sinh","column":"date_of_birth","type":"DATE"},
   {"key":"gioiTinh","label":"Giới tính","column":"gender","type":"CODE"},
   {"key":"quanHeChuHo","label":"Quan hệ với chủ hộ","type":"RELATION","headKey":"soDdcnChuHo"}]},
 {"name":"CHU_HO_TAM_TRU","label":"Chủ hộ nơi tạm trú","idKey":"soDdcnChuHo","self":false,
  "fields":[
   {"key":"soDdcnChuHo","label":"Số ĐDCN chủ hộ","column":"citizen_id","type":"CODE"},
   {"key":"soDdcnChuHo","label":"Đứng tên chủ hộ","type":"HEAD"},
   {"key":"hoTenChuHo","label":"Họ tên chủ hộ","column":"full_name","type":"TEXT"}]}]}'::jsonb
 WHERE code = 'TAM_TRU';

UPDATE procedures SET prefill_mapping = '
{"subjects":[
 {"name":"NGUOI_KHAI_BAO","label":"Người khai báo tạm vắng","idKey":"soDdcn","self":true,
  "fields":[
   {"key":"soDdcn","label":"Số định danh cá nhân","column":"citizen_id","type":"CODE"},
   {"key":"hoTen","label":"Họ, chữ đệm và tên","column":"full_name","type":"TEXT"},
   {"key":"ngaySinh","label":"Ngày, tháng, năm sinh","column":"date_of_birth","type":"DATE"},
   {"key":"gioiTinh","label":"Giới tính","column":"gender","type":"CODE"},
   {"key":"quocTich","label":"Quốc tịch","column":"nationality","type":"TEXT"},
   {"key":"tinhCuTru","label":"Tỉnh/Thành nơi cư trú","column":"permanent_province_code","type":"CODE","when":{"key":"loaiNoiCuTru","eq":"THUONG_TRU"}},
   {"key":"xaCuTru","label":"Phường/Xã nơi cư trú","column":"permanent_ward_code","type":"CODE","when":{"key":"loaiNoiCuTru","eq":"THUONG_TRU"}},
   {"key":"diaChiCuTru","label":"Địa chỉ nơi cư trú","column":"permanent_address_detail","type":"TEXT","when":{"key":"loaiNoiCuTru","eq":"THUONG_TRU"}},
   {"key":"tinhCuTru","label":"Tỉnh/Thành nơi cư trú","column":"current_province_code","type":"CODE","when":{"key":"loaiNoiCuTru","eq":"TAM_TRU"}},
   {"key":"xaCuTru","label":"Phường/Xã nơi cư trú","column":"current_ward_code","type":"CODE","when":{"key":"loaiNoiCuTru","eq":"TAM_TRU"}},
   {"key":"diaChiCuTru","label":"Địa chỉ nơi cư trú","column":"current_address_detail","type":"TEXT","when":{"key":"loaiNoiCuTru","eq":"TAM_TRU"}}]}]}'::jsonb
 WHERE code = 'TAM_VANG';

UPDATE procedures SET prefill_mapping = '
{"subjects":[
 {"name":"NGUOI_LAI_XE","label":"Người lái xe","idKey":"soCccd","self":true,
  "fields":[
   {"key":"soCccd","label":"Số CMND/CCCD","column":"citizen_id","type":"CODE"},
   {"key":"hoTen","label":"Họ và tên","column":"full_name","type":"TEXT"},
   {"key":"ngaySinh","label":"Ngày sinh","column":"date_of_birth","type":"DATE"},
   {"key":"noiThuongTru","label":"Nơi thường trú","column":"permanent_address_full","type":"ADDRESS_TEXT"},
   {"key":"noiCuTru","label":"Nơi cư trú","column":"current_address_full","type":"ADDRESS_TEXT"}]}]}'::jsonb
 WHERE code = 'GPLX';

-- Dữ liệu mẫu (mã Tỉnh/Xã: provinces.open-api.vn v2 – 1 Thành phố Hà Nội, 4 Phường Ba Đình, 8 Phường Ngọc Hà).
-- Chủ hộ chèn trước thành viên. Audit = tài khoản admin.
INSERT INTO citizen_registry (citizen_id, full_name, date_of_birth, gender, ethnicity, place_of_origin,
        permanent_province_code, permanent_province_name, permanent_ward_code, permanent_ward_name, permanent_address_detail,
        current_province_code, current_province_name, current_ward_code, current_ward_name, current_address_detail,
        id_issue_date, id_issue_place, household_head_citizen_id, relation_to_head, created_by, updated_by) VALUES
    ('001090000001', 'Nguyễn Văn An', '1990-05-20', 'NAM', 'Kinh', 'Xã Phú Xuyên, Thành phố Hà Nội',
        1, 'Thành phố Hà Nội', 4, 'Phường Ba Đình', 'Số 12 ngõ 5 phố Đội Cấn',
        1, 'Thành phố Hà Nội', 4, 'Phường Ba Đình', 'Số 12 ngõ 5 phố Đội Cấn',
        '2021-07-01', 'Cục Cảnh sát QLHC về TTXH', '001090000001', 'CHU_HO',
        '251443e3-c1c9-439a-9581-b21f6bfdaf10', '251443e3-c1c9-439a-9581-b21f6bfdaf10'),
    ('001065000005', 'Trần Văn Bảo', '1965-08-01', 'NAM', 'Kinh', 'Phường Ba Đình, Thành phố Hà Nội',
        1, 'Thành phố Hà Nội', 4, 'Phường Ba Đình', 'Số 30 phố Kim Mã',
        1, 'Thành phố Hà Nội', 4, 'Phường Ba Đình', 'Số 30 phố Kim Mã',
        '2021-07-01', 'Cục Cảnh sát QLHC về TTXH', '001065000005', 'CHU_HO',
        '251443e3-c1c9-439a-9581-b21f6bfdaf10', '251443e3-c1c9-439a-9581-b21f6bfdaf10'),
    ('001080000009', 'Trần Minh Chủ', '1980-01-01', 'NAM', 'Kinh', 'Phường Ba Đình, Thành phố Hà Nội',
        1, 'Thành phố Hà Nội', 4, 'Phường Ba Đình', 'Số 1 Hoàng Hoa Thám',
        1, 'Thành phố Hà Nội', 4, 'Phường Ba Đình', 'Số 1 Hoàng Hoa Thám',
        '2021-07-01', 'Cục Cảnh sát QLHC về TTXH', '001080000009', 'CHU_HO',
        '251443e3-c1c9-439a-9581-b21f6bfdaf10', '251443e3-c1c9-439a-9581-b21f6bfdaf10'),
    ('001192000002', 'Nguyễn Thị Hoa', '1992-03-10', 'NU', 'Kinh', 'Xã Phú Xuyên, Thành phố Hà Nội',
        1, 'Thành phố Hà Nội', 4, 'Phường Ba Đình', 'Số 12 ngõ 5 phố Đội Cấn',
        1, 'Thành phố Hà Nội', 4, 'Phường Ba Đình', 'Số 12 ngõ 5 phố Đội Cấn',
        '2021-07-01', 'Cục Cảnh sát QLHC về TTXH', '001090000001', 'VO_CHONG',
        '251443e3-c1c9-439a-9581-b21f6bfdaf10', '251443e3-c1c9-439a-9581-b21f6bfdaf10'),
    ('001090000002', 'Trần Thị Bình', '1994-11-02', 'NU', 'Kinh', 'Phường Ba Đình, Thành phố Hà Nội',
        1, 'Thành phố Hà Nội', 4, 'Phường Ba Đình', 'Số 30 phố Kim Mã',
        1, 'Thành phố Hà Nội', 8, 'Phường Ngọc Hà', 'Số 7 phố Đội Cấn',
        '2021-07-01', 'Cục Cảnh sát QLHC về TTXH', '001065000005', 'CON',
        '251443e3-c1c9-439a-9581-b21f6bfdaf10', '251443e3-c1c9-439a-9581-b21f6bfdaf10');
