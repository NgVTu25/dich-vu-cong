-- BD_DKTCTV v1.0 (QA-45):
-- 1. Đổi toàn bộ tên bảng và tên cột hiện có sang tiếng Việt không dấu viết hoa (không bọc ngoặc kép).
-- 2. Bỏ 2 cột hộ khẩu phẳng trên CONG_DAN (TBL-007).
-- 3. Tạo 5 bảng mới: HO_GIA_DINH (TBL-009), THANH_VIEN_HO (TBL-010), QUAN_HE_NHAN_THAN (TBL-011),
--    GIAY_PHEP_LAI_XE (TBL-012), GIAY_KHAM_SUC_KHOE (TBL-013).
-- 4. Chuẩn hóa tài khoản người dân mẫu (TEN_DANG_NHAP = SO_CCCD) và nạp dữ liệu mẫu cho 5 bảng mới.
-- 5. Cập nhật THU_TUC.ANH_XA_DIEN_SAN theo DD-API-CIT-010 v0.4.

-- =========================================================================
-- 1. Đổi tên bảng, cột và index hiện có sang tiếng Việt viết hoa
-- =========================================================================

-- TBL-001: users -> NGUOI_DUNG
ALTER TABLE users RENAME TO NGUOI_DUNG;
ALTER TABLE NGUOI_DUNG RENAME COLUMN username TO TEN_DANG_NHAP;
ALTER TABLE NGUOI_DUNG RENAME COLUMN password_hash TO MAT_KHAU_BAM;
ALTER TABLE NGUOI_DUNG RENAME COLUMN full_name TO HO_TEN;
ALTER TABLE NGUOI_DUNG RENAME COLUMN role TO VAI_TRO;
ALTER TABLE NGUOI_DUNG RENAME COLUMN citizen_id TO SO_CCCD;
ALTER TABLE NGUOI_DUNG RENAME COLUMN phone TO SO_DIEN_THOAI;
ALTER TABLE NGUOI_DUNG RENAME COLUMN agency TO DON_VI;
ALTER TABLE NGUOI_DUNG RENAME COLUMN province_code TO MA_TINH;
ALTER TABLE NGUOI_DUNG RENAME COLUMN province_name TO TEN_TINH;
ALTER TABLE NGUOI_DUNG RENAME COLUMN ward_code TO MA_XA;
ALTER TABLE NGUOI_DUNG RENAME COLUMN ward_name TO TEN_XA;
ALTER TABLE NGUOI_DUNG RENAME COLUMN address_detail TO DIA_CHI_CHI_TIET;
ALTER TABLE NGUOI_DUNG RENAME COLUMN status TO TRANG_THAI;
ALTER TABLE NGUOI_DUNG RENAME COLUMN reviewed_by TO ID_NGUOI_DUYET;
ALTER TABLE NGUOI_DUNG RENAME COLUMN reviewed_at TO NGAY_DUYET;
ALTER TABLE NGUOI_DUNG RENAME COLUMN review_note TO GHI_CHU_DUYET;
ALTER TABLE NGUOI_DUNG RENAME COLUMN created_at TO NGAY_TAO;
ALTER TABLE NGUOI_DUNG RENAME COLUMN created_by TO NGUOI_TAO;
ALTER TABLE NGUOI_DUNG RENAME COLUMN updated_at TO NGAY_SUA;
ALTER TABLE NGUOI_DUNG RENAME COLUMN updated_by TO NGUOI_SUA;
ALTER INDEX ux_users_citizen_id RENAME TO UX_NGUOI_DUNG_SO_CCCD;
ALTER INDEX ux_users_email_lower RENAME TO UX_NGUOI_DUNG_EMAIL_LOWER;
ALTER INDEX idx_users_status RENAME TO IDX_NGUOI_DUNG_TRANG_THAI;

-- TBL-008: procedures -> THU_TUC
ALTER TABLE procedures RENAME TO THU_TUC;
ALTER TABLE THU_TUC RENAME COLUMN code TO MA_THU_TUC;
ALTER TABLE THU_TUC RENAME COLUMN name TO TEN_THU_TUC;
ALTER TABLE THU_TUC RENAME COLUMN field TO LINH_VUC;
ALTER TABLE THU_TUC RENAME COLUMN agency TO CO_QUAN_GIAI_QUYET;
ALTER TABLE THU_TUC RENAME COLUMN processing_days TO SO_NGAY_XU_LY;
ALTER TABLE THU_TUC RENAME COLUMN fee TO LE_PHI;
ALTER TABLE THU_TUC RENAME COLUMN legal_basis TO CAN_CU_PHAP_LY;
ALTER TABLE THU_TUC RENAME COLUMN description TO MO_TA;
ALTER TABLE THU_TUC RENAME COLUMN form_schema TO BIEU_MAU_JSON;
ALTER TABLE THU_TUC RENAME COLUMN required_documents TO GIAY_TO_YEU_CAU;
ALTER TABLE THU_TUC RENAME COLUMN active TO DANG_AP_DUNG;
ALTER TABLE THU_TUC RENAME COLUMN version TO PHIEN_BAN;
ALTER TABLE THU_TUC RENAME COLUMN prefill_mapping TO ANH_XA_DIEN_SAN;
ALTER TABLE THU_TUC RENAME COLUMN created_at TO NGAY_TAO;
ALTER TABLE THU_TUC RENAME COLUMN created_by TO NGUOI_TAO;
ALTER TABLE THU_TUC RENAME COLUMN updated_at TO NGAY_SUA;
ALTER TABLE THU_TUC RENAME COLUMN updated_by TO NGUOI_SUA;

-- TBL-002: applications -> HO_SO
ALTER TABLE applications RENAME TO HO_SO;
ALTER TABLE HO_SO RENAME COLUMN code TO MA_HO_SO;
ALTER TABLE HO_SO RENAME COLUMN procedure_id TO ID_THU_TUC;
ALTER TABLE HO_SO RENAME COLUMN applicant_id TO ID_NGUOI_NOP;
ALTER TABLE HO_SO RENAME COLUMN assignee_id TO ID_CAN_BO;
ALTER TABLE HO_SO RENAME COLUMN status TO TRANG_THAI;
ALTER TABLE HO_SO RENAME COLUMN form_data TO DU_LIEU_TO_KHAI;
ALTER TABLE HO_SO RENAME COLUMN officer_note TO GHI_CHU_CAN_BO;
ALTER TABLE HO_SO RENAME COLUMN submitted_at TO NGAY_NOP;
ALTER TABLE HO_SO RENAME COLUMN due_date TO HAN_GIAI_QUYET;
ALTER TABLE HO_SO RENAME COLUMN form_version TO PHIEN_BAN_BIEU_MAU;
ALTER TABLE HO_SO RENAME COLUMN created_at TO NGAY_TAO;
ALTER TABLE HO_SO RENAME COLUMN created_by TO NGUOI_TAO;
ALTER TABLE HO_SO RENAME COLUMN updated_at TO NGAY_SUA;
ALTER TABLE HO_SO RENAME COLUMN updated_by TO NGUOI_SUA;
ALTER INDEX idx_applications_applicant RENAME TO IDX_HO_SO_NGUOI_NOP;
ALTER INDEX idx_applications_status RENAME TO IDX_HO_SO_TRANG_THAI;
ALTER INDEX idx_applications_procedure RENAME TO IDX_HO_SO_THU_TUC;
ALTER INDEX idx_applications_assignee RENAME TO IDX_HO_SO_CAN_BO;
ALTER INDEX idx_applications_submitted_at RENAME TO IDX_HO_SO_NGAY_NOP;

-- TBL-003: application_documents -> TEP_HO_SO
ALTER TABLE application_documents RENAME TO TEP_HO_SO;
ALTER TABLE TEP_HO_SO RENAME COLUMN application_id TO ID_HO_SO;
ALTER TABLE TEP_HO_SO RENAME COLUMN doc_code TO MA_GIAY_TO;
ALTER TABLE TEP_HO_SO RENAME COLUMN file_name TO TEN_TEP;
ALTER TABLE TEP_HO_SO RENAME COLUMN content_type TO LOAI_TEP;
ALTER TABLE TEP_HO_SO RENAME COLUMN size_bytes TO DUNG_LUONG;
ALTER TABLE TEP_HO_SO RENAME COLUMN storage_key TO KHOA_LUU_TRU;
ALTER TABLE TEP_HO_SO RENAME COLUMN uploaded_by TO ID_NGUOI_TAI;
ALTER TABLE TEP_HO_SO RENAME COLUMN uploaded_at TO NGAY_TAI;
ALTER TABLE TEP_HO_SO RENAME COLUMN created_at TO NGAY_TAO;
ALTER TABLE TEP_HO_SO RENAME COLUMN created_by TO NGUOI_TAO;
ALTER TABLE TEP_HO_SO RENAME COLUMN updated_at TO NGAY_SUA;
ALTER TABLE TEP_HO_SO RENAME COLUMN updated_by TO NGUOI_SUA;
ALTER INDEX idx_documents_application RENAME TO IDX_TEP_HO_SO_ID_HO_SO;

-- TBL-004: application_events -> LICH_SU_HO_SO
ALTER TABLE application_events RENAME TO LICH_SU_HO_SO;
ALTER TABLE LICH_SU_HO_SO RENAME COLUMN application_id TO ID_HO_SO;
ALTER TABLE LICH_SU_HO_SO RENAME COLUMN actor_id TO ID_NGUOI_THUC_HIEN;
ALTER TABLE LICH_SU_HO_SO RENAME COLUMN action TO THAO_TAC;
ALTER TABLE LICH_SU_HO_SO RENAME COLUMN from_status TO TRANG_THAI_TRUOC;
ALTER TABLE LICH_SU_HO_SO RENAME COLUMN to_status TO TRANG_THAI_SAU;
ALTER TABLE LICH_SU_HO_SO RENAME COLUMN comment TO GHI_CHU;
ALTER TABLE LICH_SU_HO_SO RENAME COLUMN created_at TO NGAY_TAO;
ALTER TABLE LICH_SU_HO_SO RENAME COLUMN created_by TO NGUOI_TAO;
ALTER TABLE LICH_SU_HO_SO RENAME COLUMN updated_at TO NGAY_SUA;
ALTER TABLE LICH_SU_HO_SO RENAME COLUMN updated_by TO NGUOI_SUA;
ALTER INDEX idx_events_application RENAME TO IDX_LICH_SU_HO_SO_ID;

-- TBL-005: holidays -> NGAY_NGHI_LE
ALTER TABLE holidays RENAME TO NGAY_NGHI_LE;
ALTER TABLE NGAY_NGHI_LE RENAME COLUMN holiday_date TO NGAY_NGHI;
ALTER TABLE NGAY_NGHI_LE RENAME COLUMN name TO TEN_NGAY_NGHI;
ALTER TABLE NGAY_NGHI_LE RENAME COLUMN created_at TO NGAY_TAO;
ALTER TABLE NGAY_NGHI_LE RENAME COLUMN created_by TO NGUOI_TAO;
ALTER TABLE NGAY_NGHI_LE RENAME COLUMN updated_at TO NGAY_SUA;
ALTER TABLE NGAY_NGHI_LE RENAME COLUMN updated_by TO NGUOI_SUA;

-- TBL-006: application_code_counters -> BO_DEM_MA_HO_SO
ALTER TABLE application_code_counters RENAME TO BO_DEM_MA_HO_SO;
ALTER TABLE BO_DEM_MA_HO_SO RENAME COLUMN code_date TO NGAY_CAP;
ALTER TABLE BO_DEM_MA_HO_SO RENAME COLUMN last_no TO SO_CUOI;
ALTER TABLE BO_DEM_MA_HO_SO RENAME COLUMN created_at TO NGAY_TAO;
ALTER TABLE BO_DEM_MA_HO_SO RENAME COLUMN created_by TO NGUOI_TAO;
ALTER TABLE BO_DEM_MA_HO_SO RENAME COLUMN updated_at TO NGAY_SUA;
ALTER TABLE BO_DEM_MA_HO_SO RENAME COLUMN updated_by TO NGUOI_SUA;

-- TBL-007: citizen_registry -> CONG_DAN (bỏ 2 cột hộ khẩu phẳng)
DROP INDEX IF EXISTS idx_registry_household_head;
ALTER TABLE citizen_registry RENAME TO CONG_DAN;
ALTER TABLE CONG_DAN DROP COLUMN household_head_citizen_id, DROP COLUMN relation_to_head;
ALTER TABLE CONG_DAN RENAME COLUMN citizen_id TO SO_CCCD;
ALTER TABLE CONG_DAN RENAME COLUMN full_name TO HO_TEN;
ALTER TABLE CONG_DAN RENAME COLUMN date_of_birth TO NGAY_SINH;
ALTER TABLE CONG_DAN RENAME COLUMN gender TO GIOI_TINH;
ALTER TABLE CONG_DAN RENAME COLUMN nationality TO QUOC_TICH;
ALTER TABLE CONG_DAN RENAME COLUMN ethnicity TO DAN_TOC;
ALTER TABLE CONG_DAN RENAME COLUMN place_of_origin TO QUE_QUAN;
ALTER TABLE CONG_DAN RENAME COLUMN permanent_province_code TO MA_TINH_THUONG_TRU;
ALTER TABLE CONG_DAN RENAME COLUMN permanent_province_name TO TEN_TINH_THUONG_TRU;
ALTER TABLE CONG_DAN RENAME COLUMN permanent_ward_code TO MA_XA_THUONG_TRU;
ALTER TABLE CONG_DAN RENAME COLUMN permanent_ward_name TO TEN_XA_THUONG_TRU;
ALTER TABLE CONG_DAN RENAME COLUMN permanent_address_detail TO DIA_CHI_THUONG_TRU;
ALTER TABLE CONG_DAN RENAME COLUMN current_province_code TO MA_TINH_HIEN_TAI;
ALTER TABLE CONG_DAN RENAME COLUMN current_province_name TO TEN_TINH_HIEN_TAI;
ALTER TABLE CONG_DAN RENAME COLUMN current_ward_code TO MA_XA_HIEN_TAI;
ALTER TABLE CONG_DAN RENAME COLUMN current_ward_name TO TEN_XA_HIEN_TAI;
ALTER TABLE CONG_DAN RENAME COLUMN current_address_detail TO DIA_CHI_HIEN_TAI;
ALTER TABLE CONG_DAN RENAME COLUMN id_issue_date TO NGAY_CAP_CCCD;
ALTER TABLE CONG_DAN RENAME COLUMN id_issue_place TO NOI_CAP_CCCD;
ALTER TABLE CONG_DAN RENAME COLUMN phone TO SO_DIEN_THOAI;
ALTER TABLE CONG_DAN RENAME COLUMN created_at TO NGAY_TAO;
ALTER TABLE CONG_DAN RENAME COLUMN created_by TO NGUOI_TAO;
ALTER TABLE CONG_DAN RENAME COLUMN updated_at TO NGAY_SUA;
ALTER TABLE CONG_DAN RENAME COLUMN updated_by TO NGUOI_SUA;

-- =========================================================================
-- 2. Tạo 5 bảng mới (TBL-009 .. TBL-013)
-- =========================================================================

-- TBL-009: HO_GIA_DINH
CREATE TABLE HO_GIA_DINH (
    ID               UUID         PRIMARY KEY,
    MA_HO            VARCHAR(30)  NOT NULL UNIQUE,
    LOAI_HO          VARCHAR(20)  NOT NULL CHECK (LOAI_HO IN ('THUONG_TRU', 'TAM_TRU')),
    SO_CCCD_CHU_HO   VARCHAR(12)  NOT NULL REFERENCES CONG_DAN (SO_CCCD),
    SO_CCCD_CHU_SO_HUU VARCHAR(12) REFERENCES CONG_DAN (SO_CCCD),
    MA_TINH          INT          NOT NULL,
    TEN_TINH         VARCHAR(100) NOT NULL,
    MA_XA            INT          NOT NULL,
    TEN_XA           VARCHAR(100) NOT NULL,
    DIA_CHI_CHI_TIET VARCHAR(255) NOT NULL,
    HIEU_LUC_TU      DATE         NOT NULL,
    HIEU_LUC_DEN     DATE,
    TRANG_THAI       VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE' CHECK (TRANG_THAI IN ('ACTIVE', 'INACTIVE')),
    NGAY_TAO         TIMESTAMPTZ  NOT NULL DEFAULT now(),
    NGUOI_TAO        UUID         NOT NULL,
    NGAY_SUA         TIMESTAMPTZ  NOT NULL DEFAULT now(),
    NGUOI_SUA        UUID         NOT NULL
);
CREATE INDEX IDX_HO_GIA_DINH_CHU_HO ON HO_GIA_DINH (SO_CCCD_CHU_HO);
CREATE INDEX IDX_HO_GIA_DINH_CHU_SO_HUU ON HO_GIA_DINH (SO_CCCD_CHU_SO_HUU);
CREATE INDEX IDX_HO_GIA_DINH_LOAI_TT ON HO_GIA_DINH (LOAI_HO, TRANG_THAI);

-- TBL-010: THANH_VIEN_HO
CREATE TABLE THANH_VIEN_HO (
    ID                 UUID        PRIMARY KEY,
    ID_HO_GIA_DINH     UUID        NOT NULL REFERENCES HO_GIA_DINH (ID),
    SO_CCCD            VARCHAR(12) NOT NULL REFERENCES CONG_DAN (SO_CCCD),
    QUAN_HE_VOI_CHU_HO VARCHAR(20) NOT NULL CHECK (QUAN_HE_VOI_CHU_HO IN
        ('CHU_HO', 'VO_CHONG', 'CON', 'BO_ME', 'ANH_CHI_EM', 'ONG_BA', 'CHAU', 'O_THUE_NHO', 'KHAC')),
    NGAY_VAO_HO        DATE        NOT NULL,
    NGAY_ROI_HO        DATE,
    HIEU_LUC_DEN       DATE,
    DANG_CU_TRU        BOOLEAN     NOT NULL DEFAULT TRUE,
    NGAY_TAO           TIMESTAMPTZ NOT NULL DEFAULT now(),
    NGUOI_TAO          UUID        NOT NULL,
    NGAY_SUA           TIMESTAMPTZ NOT NULL DEFAULT now(),
    NGUOI_SUA          UUID        NOT NULL
);
CREATE INDEX IDX_THANH_VIEN_HO_CCCD ON THANH_VIEN_HO (SO_CCCD);
CREATE INDEX IDX_THANH_VIEN_HO_HDG ON THANH_VIEN_HO (ID_HO_GIA_DINH);
CREATE UNIQUE INDEX UX_THANH_VIEN_HO_ACTIVE
    ON THANH_VIEN_HO (ID_HO_GIA_DINH, SO_CCCD) WHERE DANG_CU_TRU = TRUE;
CREATE UNIQUE INDEX UX_THANH_VIEN_HO_CHU_HO
    ON THANH_VIEN_HO (ID_HO_GIA_DINH) WHERE QUAN_HE_VOI_CHU_HO = 'CHU_HO' AND DANG_CU_TRU = TRUE;

-- TBL-011: QUAN_HE_NHAN_THAN
CREATE TABLE QUAN_HE_NHAN_THAN (
    ID                 UUID        PRIMARY KEY,
    SO_CCCD            VARCHAR(12) NOT NULL REFERENCES CONG_DAN (SO_CCCD),
    SO_CCCD_LIEN_QUAN  VARCHAR(12) NOT NULL REFERENCES CONG_DAN (SO_CCCD),
    LOAI_QUAN_HE       VARCHAR(20) NOT NULL CHECK (LOAI_QUAN_HE IN
        ('CHA', 'ME', 'CON', 'VO_CHONG', 'NGUOI_GIAM_HO', 'ANH_CHI_EM')),
    HIEU_LUC_TU        DATE,
    HIEU_LUC_DEN       DATE,
    DANG_HIEU_LUC      BOOLEAN     NOT NULL DEFAULT TRUE,
    NGAY_TAO           TIMESTAMPTZ NOT NULL DEFAULT now(),
    NGUOI_TAO          UUID        NOT NULL,
    NGAY_SUA           TIMESTAMPTZ NOT NULL DEFAULT now(),
    NGUOI_SUA          UUID        NOT NULL,
    CHECK (SO_CCCD <> SO_CCCD_LIEN_QUAN),
    UNIQUE (SO_CCCD, SO_CCCD_LIEN_QUAN, LOAI_QUAN_HE)
);
CREATE INDEX IDX_QHNT_SO_CCCD ON QUAN_HE_NHAN_THAN (SO_CCCD);
CREATE INDEX IDX_QHNT_LIEN_QUAN ON QUAN_HE_NHAN_THAN (SO_CCCD_LIEN_QUAN);

-- TBL-012: GIAY_PHEP_LAI_XE
CREATE TABLE GIAY_PHEP_LAI_XE (
    SO_GPLX              VARCHAR(12)  PRIMARY KEY CHECK (SO_GPLX ~ '^[0-9]{12}$'),
    SO_CCCD              VARCHAR(12)  NOT NULL REFERENCES CONG_DAN (SO_CCCD),
    HANG_GPLX            VARCHAR(20)  NOT NULL CHECK (HANG_GPLX IN
        ('A1', 'A', 'B1', 'B', 'C1', 'C', 'D1', 'D2', 'D', 'BE', 'C1E', 'CE', 'D1E', 'D2E', 'DE')),
    DON_VI_CAP           VARCHAR(255) NOT NULL,
    NGAY_CAP             DATE         NOT NULL,
    NGAY_HET_HAN         DATE,
    NGAY_TRUNG_TUYEN     DATE,
    CHAT_LIEU            VARCHAR(10)  NOT NULL DEFAULT 'PET' CHECK (CHAT_LIEU IN ('PET', 'GIAY')),
    TRANG_THAI           VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE' CHECK (TRANG_THAI IN
        ('ACTIVE', 'EXPIRED', 'SUSPENDED', 'REVOKED', 'LOST')),
    BI_TUOC_DEN_NGAY     DATE,
    DIEM_GPLX            INT          NOT NULL DEFAULT 12 CHECK (DIEM_GPLX BETWEEN 0 AND 12),
    SO_CCCD_TREN_BANG    VARCHAR(12),
    THUONG_TRU_TREN_BANG VARCHAR(500),
    NGAY_TAO             TIMESTAMPTZ  NOT NULL DEFAULT now(),
    NGUOI_TAO            UUID         NOT NULL,
    NGAY_SUA             TIMESTAMPTZ  NOT NULL DEFAULT now(),
    NGUOI_SUA            UUID         NOT NULL
);
CREATE INDEX IDX_GPLX_SO_CCCD ON GIAY_PHEP_LAI_XE (SO_CCCD);
CREATE INDEX IDX_GPLX_TRANG_THAI ON GIAY_PHEP_LAI_XE (TRANG_THAI);

-- TBL-013: GIAY_KHAM_SUC_KHOE
CREATE TABLE GIAY_KHAM_SUC_KHOE (
    SO_GKSK            VARCHAR(50)  PRIMARY KEY,
    SO_CCCD            VARCHAR(12)  NOT NULL REFERENCES CONG_DAN (SO_CCCD),
    NOI_KHAM           VARCHAR(255) NOT NULL,
    NGAY_KET_LUAN      DATE         NOT NULL,
    BAC_SI_KET_LUAN    VARCHAR(150) NOT NULL,
    KET_LUAN           VARCHAR(255) NOT NULL,
    HANG_DU_DIEU_KIEN  VARCHAR(100),
    DU_DIEU_KIEN       BOOLEAN      NOT NULL DEFAULT TRUE,
    HIEU_LUC_DEN       DATE         NOT NULL,
    NGAY_TAO           TIMESTAMPTZ  NOT NULL DEFAULT now(),
    NGUOI_TAO          UUID         NOT NULL,
    NGAY_SUA           TIMESTAMPTZ  NOT NULL DEFAULT now(),
    NGUOI_SUA          UUID         NOT NULL
);
CREATE INDEX IDX_GKSK_SO_CCCD ON GIAY_KHAM_SUC_KHOE (SO_CCCD);

-- =========================================================================
-- 3. Chuẩn hóa tài khoản người dân mẫu (TEN_DANG_NHAP = SO_CCCD) & seed dữ liệu mẫu
-- =========================================================================

UPDATE NGUOI_DUNG
   SET TEN_DANG_NHAP = '001090000001',
       EMAIL = 'nguyen.van.an@example.vn',
       SO_DIEN_THOAI = '0912345601',
       MA_TINH = 1,
       TEN_TINH = 'Thành phố Hà Nội',
       MA_XA = 4,
       TEN_XA = 'Phường Ba Đình',
       DIA_CHI_CHI_TIET = 'Số 12 ngõ 5 phố Đội Cấn',
       NGAY_SUA = now(),
       NGUOI_SUA = '251443e3-c1c9-439a-9581-b21f6bfdaf10'
 WHERE ID = '4ac99b77-6a33-4bbe-9f26-c39af18aab6e';

UPDATE NGUOI_DUNG
   SET TEN_DANG_NHAP = '001090000002',
       EMAIL = 'tran.thi.binh@example.vn',
       SO_DIEN_THOAI = '0912345602',
       MA_TINH = 1,
       TEN_TINH = 'Thành phố Hà Nội',
       MA_XA = 8,
       TEN_XA = 'Phường Ngọc Hà',
       DIA_CHI_CHI_TIET = 'Số 7 phố Đội Cấn',
       NGAY_SUA = now(),
       NGUOI_SUA = '251443e3-c1c9-439a-9581-b21f6bfdaf10'
 WHERE ID = 'b3784f18-e38a-4d7a-8720-b36fe756a45e';

INSERT INTO NGUOI_DUNG (ID, TEN_DANG_NHAP, MAT_KHAU_BAM, HO_TEN, VAI_TRO, SO_CCCD, EMAIL, SO_DIEN_THOAI,
                        MA_TINH, TEN_TINH, MA_XA, TEN_XA, DIA_CHI_CHI_TIET,
                        TRANG_THAI, NGUOI_TAO, NGUOI_SUA) VALUES
    ('11111111-1111-4111-8111-000000000001', '001192000002',
     '$2a$10$Z0PsTisNQNcm5q8aqauMve8i3W1xeYiwGzYLzuCBHbOwgMBVOvGbu',
     'Nguyễn Thị Hoa', 'CITIZEN', '001192000002', 'nguyen.thi.hoa@example.vn', '0912345603',
     1, 'Thành phố Hà Nội', 4, 'Phường Ba Đình', 'Số 12 ngõ 5 phố Đội Cấn',
     'ACTIVE', '251443e3-c1c9-439a-9581-b21f6bfdaf10', '251443e3-c1c9-439a-9581-b21f6bfdaf10'),
    ('11111111-1111-4111-8111-000000000002', '001065000005',
     '$2a$10$Z0PsTisNQNcm5q8aqauMve8i3W1xeYiwGzYLzuCBHbOwgMBVOvGbu',
     'Trần Văn Bảo', 'CITIZEN', '001065000005', 'tran.van.bao@example.vn', '0912345604',
     1, 'Thành phố Hà Nội', 4, 'Phường Ba Đình', 'Số 30 phố Kim Mã',
     'ACTIVE', '251443e3-c1c9-439a-9581-b21f6bfdaf10', '251443e3-c1c9-439a-9581-b21f6bfdaf10'),
    ('11111111-1111-4111-8111-000000000003', '001080000009',
     '$2a$10$Z0PsTisNQNcm5q8aqauMve8i3W1xeYiwGzYLzuCBHbOwgMBVOvGbu',
     'Trần Minh Chủ', 'CITIZEN', '001080000009', 'tran.minh.chu@example.vn', '0912345605',
     1, 'Thành phố Hà Nội', 4, 'Phường Ba Đình', 'Số 1 Hoàng Hoa Thám',
     'ACTIVE', '251443e3-c1c9-439a-9581-b21f6bfdaf10', '251443e3-c1c9-439a-9581-b21f6bfdaf10');

-- Hộ gia đình mẫu
INSERT INTO HO_GIA_DINH (ID, MA_HO, LOAI_HO, SO_CCCD_CHU_HO, SO_CCCD_CHU_SO_HUU,
                         MA_TINH, TEN_TINH, MA_XA, TEN_XA, DIA_CHI_CHI_TIET,
                         HIEU_LUC_TU, HIEU_LUC_DEN, TRANG_THAI, NGUOI_TAO, NGUOI_SUA) VALUES
    ('22222222-2222-4222-8222-000000000001', 'HK-001', 'THUONG_TRU', '001090000001', '001090000001',
     1, 'Thành phố Hà Nội', 4, 'Phường Ba Đình', 'Số 12 ngõ 5 phố Đội Cấn',
     '2020-01-01', NULL, 'ACTIVE', '251443e3-c1c9-439a-9581-b21f6bfdaf10', '251443e3-c1c9-439a-9581-b21f6bfdaf10'),
    ('22222222-2222-4222-8222-000000000002', 'HK-002', 'THUONG_TRU', '001065000005', '001065000005',
     1, 'Thành phố Hà Nội', 4, 'Phường Ba Đình', 'Số 30 phố Kim Mã',
     '2015-01-01', NULL, 'ACTIVE', '251443e3-c1c9-439a-9581-b21f6bfdaf10', '251443e3-c1c9-439a-9581-b21f6bfdaf10'),
    ('22222222-2222-4222-8222-000000000003', 'TT-001', 'TAM_TRU', '001080000009', '001080000009',
     1, 'Thành phố Hà Nội', 4, 'Phường Ba Đình', 'Số 1 Hoàng Hoa Thám',
     '2026-01-01', '2027-12-31', 'ACTIVE', '251443e3-c1c9-439a-9581-b21f6bfdaf10', '251443e3-c1c9-439a-9581-b21f6bfdaf10'),
    ('22222222-2222-4222-8222-000000000004', 'TT-002', 'TAM_TRU', '001090000002', '001080000009',
     1, 'Thành phố Hà Nội', 8, 'Phường Ngọc Hà', 'Số 7 phố Đội Cấn',
     '2026-01-01', '2027-06-30', 'ACTIVE', '251443e3-c1c9-439a-9581-b21f6bfdaf10', '251443e3-c1c9-439a-9581-b21f6bfdaf10');

-- Thành viên hộ gia đình
INSERT INTO THANH_VIEN_HO (ID, ID_HO_GIA_DINH, SO_CCCD, QUAN_HE_VOI_CHU_HO, NGAY_VAO_HO, HIEU_LUC_DEN, DANG_CU_TRU, NGUOI_TAO, NGUOI_SUA) VALUES
    ('33333333-3333-4333-8333-000000000001', '22222222-2222-4222-8222-000000000001', '001090000001', 'CHU_HO', '2020-01-01', NULL, TRUE, '251443e3-c1c9-439a-9581-b21f6bfdaf10', '251443e3-c1c9-439a-9581-b21f6bfdaf10'),
    ('33333333-3333-4333-8333-000000000002', '22222222-2222-4222-8222-000000000001', '001192000002', 'VO_CHONG', '2020-01-01', NULL, TRUE, '251443e3-c1c9-439a-9581-b21f6bfdaf10', '251443e3-c1c9-439a-9581-b21f6bfdaf10'),
    ('33333333-3333-4333-8333-000000000003', '22222222-2222-4222-8222-000000000002', '001065000005', 'CHU_HO', '2015-01-01', NULL, TRUE, '251443e3-c1c9-439a-9581-b21f6bfdaf10', '251443e3-c1c9-439a-9581-b21f6bfdaf10'),
    ('33333333-3333-4333-8333-000000000004', '22222222-2222-4222-8222-000000000002', '001090000002', 'CON', '2015-01-01', NULL, TRUE, '251443e3-c1c9-439a-9581-b21f6bfdaf10', '251443e3-c1c9-439a-9581-b21f6bfdaf10'),
    ('33333333-3333-4333-8333-000000000005', '22222222-2222-4222-8222-000000000003', '001080000009', 'CHU_HO', '2026-01-01', '2027-12-31', TRUE, '251443e3-c1c9-439a-9581-b21f6bfdaf10', '251443e3-c1c9-439a-9581-b21f6bfdaf10'),
    ('33333333-3333-4333-8333-000000000006', '22222222-2222-4222-8222-000000000004', '001090000002', 'CHU_HO', '2026-01-01', '2027-06-30', TRUE, '251443e3-c1c9-439a-9581-b21f6bfdaf10', '251443e3-c1c9-439a-9581-b21f6bfdaf10');

-- Quan hệ nhân thân
INSERT INTO QUAN_HE_NHAN_THAN (ID, SO_CCCD, SO_CCCD_LIEN_QUAN, LOAI_QUAN_HE, HIEU_LUC_TU, DANG_HIEU_LUC, NGUOI_TAO, NGUOI_SUA) VALUES
    ('44444444-4444-4444-8444-000000000001', '001090000001', '001192000002', 'VO_CHONG', '2018-05-01', TRUE, '251443e3-c1c9-439a-9581-b21f6bfdaf10', '251443e3-c1c9-439a-9581-b21f6bfdaf10'),
    ('44444444-4444-4444-8444-000000000002', '001192000002', '001090000001', 'VO_CHONG', '2018-05-01', TRUE, '251443e3-c1c9-439a-9581-b21f6bfdaf10', '251443e3-c1c9-439a-9581-b21f6bfdaf10'),
    ('44444444-4444-4444-8444-000000000003', '001090000002', '001065000005', 'CHA', '1994-11-02', TRUE, '251443e3-c1c9-439a-9581-b21f6bfdaf10', '251443e3-c1c9-439a-9581-b21f6bfdaf10'),
    ('44444444-4444-4444-8444-000000000004', '001065000005', '001090000002', 'CON', '1994-11-02', TRUE, '251443e3-c1c9-439a-9581-b21f6bfdaf10', '251443e3-c1c9-439a-9581-b21f6bfdaf10');

-- Giấy phép lái xe mẫu
INSERT INTO GIAY_PHEP_LAI_XE (SO_GPLX, SO_CCCD, HANG_GPLX, DON_VI_CAP, NGAY_CAP, NGAY_HET_HAN, NGAY_TRUNG_TUYEN,
                              CHAT_LIEU, TRANG_THAI, BI_TUOC_DEN_NGAY, DIEM_GPLX,
                              SO_CCCD_TREN_BANG, THUONG_TRU_TREN_BANG, NGUOI_TAO, NGUOI_SUA) VALUES
    ('012090000001', '001090000001', 'B', 'Cục Cảnh sát giao thông', '2017-01-15', '2027-01-15', '2017-01-10',
     'PET', 'ACTIVE', NULL, 12,
     '001090000001', 'Số 12 ngõ 5 phố Đội Cấn, Phường Ba Đình, Thành phố Hà Nội',
     '251443e3-c1c9-439a-9581-b21f6bfdaf10', '251443e3-c1c9-439a-9581-b21f6bfdaf10'),
    ('012090000002', '001090000002', 'A1', 'Sở GTVT Thành phố Hà Nội', '2018-06-01', NULL, '2018-05-20',
     'PET', 'SUSPENDED', '2027-06-01', 6,
     '001090000002', 'Số 30 phố Kim Mã, Phường Ba Đình, Thành phố Hà Nội',
     '251443e3-c1c9-439a-9581-b21f6bfdaf10', '251443e3-c1c9-439a-9581-b21f6bfdaf10'),
    ('012065000005', '001065000005', 'B1', 'Sở GTVT Thành phố Hà Nội', '2015-03-01', '2025-03-01', '2015-02-20',
     'GIAY', 'EXPIRED', NULL, 12,
     '001065000005', 'Số 30 phố Kim Mã, Phường Ba Đình, Thành phố Hà Nội',
     '251443e3-c1c9-439a-9581-b21f6bfdaf10', '251443e3-c1c9-439a-9581-b21f6bfdaf10');

-- Giấy khám sức khỏe điện tử mẫu
INSERT INTO GIAY_KHAM_SUC_KHOE (SO_GKSK, SO_CCCD, NOI_KHAM, NGAY_KET_LUAN, BAC_SI_KET_LUAN, KET_LUAN,
                                HANG_DU_DIEU_KIEN, DU_DIEU_KIEN, HIEU_LUC_DEN, NGUOI_TAO, NGUOI_SUA) VALUES
    ('GKSK-2026-0001', '001090000001', 'Bệnh viện Bạch Mai', '2026-10-01', 'BS. Nguyễn Minh Tuấn',
     'Đủ điều kiện sức khỏe lái xe hạng B', 'A1,B', TRUE, '2027-10-01',
     '251443e3-c1c9-439a-9581-b21f6bfdaf10', '251443e3-c1c9-439a-9581-b21f6bfdaf10'),
    ('GKSK-2024-0002', '001090000002', 'Bệnh viện Đa khoa Xanh Pôn', '2024-01-10', 'BS. Lê Thị Lan',
     'Đủ điều kiện sức khỏe lái xe hạng A1', 'A1', TRUE, '2025-01-10',
     '251443e3-c1c9-439a-9581-b21f6bfdaf10', '251443e3-c1c9-439a-9581-b21f6bfdaf10');

-- =========================================================================
-- 4. Cập nhật THU_TUC.ANH_XA_DIEN_SAN theo DD-API-CIT-010 v0.4
-- =========================================================================

UPDATE THU_TUC SET ANH_XA_DIEN_SAN = '
{"subjects":[
 {"name":"NGUOI_DE_NGHI","label":"Người đề nghị","idKey":"soDinhDanh","self":true,"source":"CONG_DAN",
  "prefillWhen":{"key":"doiTuongKhai","eq":"CHINH_CHU"},
  "fields":[
   {"key":"soDinhDanh","label":"Số định danh cá nhân","column":"SO_CCCD","type":"CODE"},
   {"key":"hoTen","label":"Họ, chữ đệm và tên","column":"HO_TEN","type":"TEXT"},
   {"key":"ngaySinh","label":"Ngày, tháng, năm sinh","column":"NGAY_SINH","type":"DATE"},
   {"key":"gioiTinh","label":"Giới tính","column":"GIOI_TINH","type":"CODE"},
   {"key":"sdtLienHe","label":"SĐT liên hệ","source":"NGUOI_DUNG","column":"SO_DIEN_THOAI","type":"CODE","lock":false},
   {"key":"email","label":"Email","source":"NGUOI_DUNG","column":"EMAIL","type":"TEXT","lock":false},
   {"key":"quanHeChuHo","label":"Quan hệ với chủ hộ","type":"RELATION","headKey":"soDdcnChuHo"},
   {"key":"thoiHanTamTruDenNgay","label":"Thời hạn tạm trú đề nghị","type":"WITHIN_HEAD_TERM","headKey":"soDdcnChuHo"}]},
 {"name":"CHU_HO_TAM_TRU","label":"Chủ hộ nơi tạm trú","idKey":"soDdcnChuHo","self":false,"source":"CONG_DAN",
  "fields":[
   {"key":"soDdcnChuHo","label":"Số ĐDCN chủ hộ","column":"SO_CCCD","type":"CODE"},
   {"key":"soDdcnChuHo","label":"Đứng tên chủ hộ","type":"HEAD"},
   {"key":"hoTenChuHo","label":"Họ tên chủ hộ","column":"HO_TEN","type":"TEXT"}]},
 {"name":"THANH_VIEN_CUNG_THAY_DOI","label":"Thành viên cùng thay đổi","arrayKey":"thanhVienCungThayDoi","idKey":"soDdcn","self":false,"source":"CONG_DAN",
  "fields":[
   {"key":"soDdcn","label":"Số ĐDCN thành viên","column":"SO_CCCD","type":"CODE"},
   {"key":"hoTen","label":"Họ và tên thành viên","column":"HO_TEN","type":"TEXT"},
   {"key":"soDdcn","label":"Cùng hộ gia đình với người đề nghị","type":"SAME_HOUSEHOLD"}]},
 {"name":"NGUOI_XIN_Y_KIEN","label":"Người cần xin ý kiến VNeID","arrayKey":"danhSachXinYKien","idKey":"soDdcn","self":false,"source":"CONG_DAN",
  "fields":[
   {"key":"soDdcn","label":"Số ĐDCN người xin ý kiến","column":"SO_CCCD","type":"CODE"},
   {"key":"hoTen","label":"Họ và tên người xin ý kiến","column":"HO_TEN","type":"TEXT"},
   {"key":"vaiTro","label":"Vai trò xin ý kiến","type":"CONSENT_ROLE","headKey":"soDdcnChuHo"}]}]}'::jsonb,
    NGAY_SUA = now()
 WHERE MA_THU_TUC = 'TAM_TRU';

UPDATE THU_TUC SET ANH_XA_DIEN_SAN = '
{"subjects":[
 {"name":"NGUOI_KHAI_BAO","label":"Người khai báo tạm vắng","idKey":"soDdcn","self":true,"source":"CONG_DAN",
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
   {"key":"diaChiCuTru","label":"Địa chỉ nơi cư trú","source":"HO_GIA_DINH","householdType":"TAM_TRU","column":"DIA_CHI_CHI_TIET","type":"TEXT","when":{"key":"loaiNoiCuTru","eq":"TAM_TRU"}}]}]}'::jsonb,
    NGAY_SUA = now()
 WHERE MA_THU_TUC = 'TAM_VANG';

UPDATE THU_TUC SET ANH_XA_DIEN_SAN = '
{"subjects":[
 {"name":"NGUOI_LAI_XE","label":"Người lái xe","idKey":"soCccd","self":true,"source":"CONG_DAN",
  "fields":[
   {"key":"soCccd","label":"Số CMND/CCCD","column":"SO_CCCD","type":"CODE"},
   {"key":"hoTen","label":"Họ và tên","column":"HO_TEN","type":"TEXT"},
   {"key":"ngaySinh","label":"Ngày sinh","column":"NGAY_SINH","type":"DATE"},
   {"key":"noiThuongTru","label":"Nơi thường trú","column":"DIA_CHI_THUONG_TRU_DAY_DU","type":"ADDRESS_TEXT"},
   {"key":"noiCuTru","label":"Nơi cư trú","column":"DIA_CHI_HIEN_TAI_DAY_DU","type":"ADDRESS_TEXT"},
   {"key":"hoTenLienHe","label":"Họ tên liên hệ","source":"NGUOI_DUNG","column":"HO_TEN","type":"TEXT","lock":false},
   {"key":"soDienThoaiLienHe","label":"Số điện thoại liên hệ","source":"NGUOI_DUNG","column":"SO_DIEN_THOAI","type":"CODE","lock":false},
   {"key":"thuDienTu","label":"Email liên hệ","source":"NGUOI_DUNG","column":"EMAIL","type":"TEXT","lock":false}]},
 {"name":"GIAY_PHEP_LAI_XE","label":"Giấy phép lái xe hiện có","idKey":"soGplx","self":true,"source":"GIAY_PHEP_LAI_XE",
  "fields":[
   {"key":"soGplx","label":"Số GPLX","column":"SO_GPLX","type":"CODE"},
   {"key":"donViCapGplx","label":"Đơn vị cấp","column":"DON_VI_CAP","type":"TEXT"},
   {"key":"ngayCapGplx","label":"Ngày cấp GPLX","column":"NGAY_CAP","type":"DATE"},
   {"key":"ngayHetHanGplx","label":"Ngày hết hạn GPLX","column":"NGAY_HET_HAN","type":"DATE"},
   {"key":"hangGplx","label":"Hạng GPLX","column":"HANG_GPLX","type":"CODE"},
   {"key":"ngayTrungTuyen","label":"Ngày trúng tuyển","column":"NGAY_TRUNG_TUYEN","type":"DATE"},
   {"key":"soGplx","label":"Tình trạng GPLX (không bị tước/thu hồi)","type":"LICENSE_STATUS"}]},
 {"name":"GIAY_KHAM_SUC_KHOE","label":"Giấy khám sức khỏe điện tử","idKey":"soGkskDienTu","self":true,"source":"GIAY_KHAM_SUC_KHOE",
  "fields":[
   {"key":"soGkskDienTu","label":"Số giấy khám sức khỏe điện tử","column":"SO_GKSK","type":"CODE","lock":false},
   {"key":"noiKhamBenh","label":"Nơi khám bệnh","column":"NOI_KHAM","type":"TEXT","lock":false},
   {"key":"ngayKetLuan","label":"Ngày kết luận","column":"NGAY_KET_LUAN","type":"DATE","lock":false},
   {"key":"bacSiKetLuan","label":"Bác sĩ kết luận","column":"BAC_SI_KET_LUAN","type":"TEXT","lock":false},
   {"key":"ketLuanSucKhoe","label":"Kết luận sức khỏe","column":"KET_LUAN","type":"TEXT","lock":false},
   {"key":"soGkskDienTu","label":"Hiệu lực GKSK điện tử","type":"HEALTH_CERT_VALID"}]}]}'::jsonb,
    NGAY_SUA = now()
 WHERE MA_THU_TUC = 'GPLX';
