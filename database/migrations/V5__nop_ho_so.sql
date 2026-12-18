-- BD_DKTCTV v0.6 – nộp hồ sơ (F-CIT-004..007): TBL-002..TBL-006, QA-03, QA-04, QA-05, QA-09, QA-10, QA-20.

-- TBL-002 applications ------------------------------------------------------------------------
-- QA-03: đổi tên trạng thái SUPPLEMENT_REQUIRED → NEED_SUPPLEMENT
ALTER TABLE applications DROP CONSTRAINT applications_status_check;
UPDATE applications SET status = 'NEED_SUPPLEMENT' WHERE status = 'SUPPLEMENT_REQUIRED';
ALTER TABLE applications ADD CONSTRAINT applications_status_check CHECK (status IN
    ('DRAFT', 'SUBMITTED', 'IN_REVIEW', 'NEED_SUPPLEMENT', 'APPROVED', 'REJECTED'));

-- Hồ sơ nháp chưa có mã: mã sinh khi nộp (QA-09). UNIQUE vẫn giữ (nhiều NULL không vi phạm).
ALTER TABLE applications ALTER COLUMN code DROP NOT NULL;

-- QA-05: phiên bản biểu mẫu của hồ sơ; QA-04: cột audit
ALTER TABLE applications
    ADD COLUMN form_version INT,
    ADD COLUMN created_by   UUID,
    ADD COLUMN updated_by   UUID;
UPDATE applications a
   SET form_version = p.version, created_by = a.applicant_id, updated_by = a.applicant_id
  FROM procedures p
 WHERE p.id = a.procedure_id;
ALTER TABLE applications
    ALTER COLUMN form_version SET NOT NULL,
    ALTER COLUMN created_by SET NOT NULL,
    ALTER COLUMN updated_by SET NOT NULL;

-- Chỉ mục theo BD PhiChucNang (mã TTHC, cán bộ, thời điểm nộp)
CREATE INDEX idx_applications_procedure ON applications (procedure_id);
CREATE INDEX idx_applications_assignee ON applications (assignee_id);
CREATE INDEX idx_applications_submitted_at ON applications (submitted_at);

-- TBL-003 application_documents: cột audit ------------------------------------------------------
ALTER TABLE application_documents
    ADD COLUMN created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    ADD COLUMN created_by UUID,
    ADD COLUMN updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    ADD COLUMN updated_by UUID;
UPDATE application_documents
   SET created_at = uploaded_at, updated_at = uploaded_at, created_by = uploaded_by, updated_by = uploaded_by;
ALTER TABLE application_documents
    ALTER COLUMN created_by SET NOT NULL,
    ALTER COLUMN updated_by SET NOT NULL;

-- TBL-004 application_events: cột audit ---------------------------------------------------------
ALTER TABLE application_events
    ADD COLUMN created_by UUID,
    ADD COLUMN updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    ADD COLUMN updated_by UUID;
UPDATE application_events SET updated_at = created_at, created_by = actor_id, updated_by = actor_id;
ALTER TABLE application_events
    ALTER COLUMN created_by SET NOT NULL,
    ALTER COLUMN updated_by SET NOT NULL;

-- TBL-005 holidays: ngày nghỉ lễ không tính vào hạn giải quyết (QA-10). Dữ liệu chờ QA-23.
CREATE TABLE holidays (
    holiday_date DATE         PRIMARY KEY,
    name         VARCHAR(150) NOT NULL,
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    created_by   UUID         NOT NULL,
    updated_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_by   UUID         NOT NULL
);

-- TBL-006 application_code_counters: số thứ tự mã hồ sơ trong ngày (QA-09, QA-21)
CREATE TABLE application_code_counters (
    code_date  DATE        PRIMARY KEY,
    last_no    INT         NOT NULL CHECK (last_no BETWEEN 1 AND 999999),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    created_by UUID        NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_by UUID        NOT NULL
);

-- QA-20: ảnh chân dung 3x4 GPLX chỉ jpg/jpeg/png, tối đa 700 KB (thuộc tính fileTypes, maxSizeKb)
UPDATE procedures
   SET required_documents = (
         SELECT jsonb_agg(
                  CASE WHEN d ->> 'code' = 'ANH_CHAN_DUNG_3X4'
                       THEN d || '{"fileTypes": ["jpg", "jpeg", "png"], "maxSizeKb": 700}'::jsonb
                       ELSE d END
                  ORDER BY ord)
           FROM jsonb_array_elements(required_documents) WITH ORDINALITY AS t(d, ord)),
       updated_at = now()
 WHERE code = 'GPLX';
