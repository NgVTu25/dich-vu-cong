-- TBL-014: mỗi dòng là một lần đăng nhập còn hiệu lực. Chỉ lưu mã băm SHA-256, không lưu token làm mới.
CREATE TABLE PHIEN_DANG_NHAP (
    ID            UUID        PRIMARY KEY,
    ID_NGUOI_DUNG UUID        NOT NULL REFERENCES NGUOI_DUNG (ID) ON DELETE CASCADE,
    MA_BAM        CHAR(64)    NOT NULL UNIQUE,
    MA_BAM_TRUOC  CHAR(64)    UNIQUE,
    HET_HAN_LUC   TIMESTAMPTZ NOT NULL,
    NGAY_TAO      TIMESTAMPTZ NOT NULL DEFAULT now(),
    NGUOI_TAO     UUID        NOT NULL,
    NGAY_SUA      TIMESTAMPTZ NOT NULL DEFAULT now(),
    NGUOI_SUA     UUID        NOT NULL
);
CREATE INDEX IDX_PHIEN_DANG_NHAP_NGUOI_DUNG ON PHIEN_DANG_NHAP (ID_NGUOI_DUNG);
COMMENT ON COLUMN PHIEN_DANG_NHAP.MA_BAM_TRUOC IS 'Mã băm của token vừa bị thay, dùng để phát hiện token cũ bị dùng lại';
COMMENT ON COLUMN PHIEN_DANG_NHAP.NGAY_SUA IS 'Thời điểm thay token gần nhất';
