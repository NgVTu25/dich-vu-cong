-- Lược đồ dữ liệu dùng chung cho phân hệ người dân và phân hệ cán bộ

CREATE TABLE users (
    id              UUID PRIMARY KEY,
    username        VARCHAR(64)  NOT NULL UNIQUE,
    password_hash   VARCHAR(100) NOT NULL,
    full_name       VARCHAR(150) NOT NULL,
    role            VARCHAR(20)  NOT NULL CHECK (role IN ('CITIZEN', 'OFFICER', 'ADMIN')),
    citizen_id      VARCHAR(12),            -- số định danh cá nhân (người dân)
    email           VARCHAR(150),
    phone           VARCHAR(20),
    agency          VARCHAR(150),           -- đơn vị công tác (cán bộ)
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE procedures (
    id                  UUID PRIMARY KEY,
    code                VARCHAR(50)  NOT NULL UNIQUE,
    name                VARCHAR(255) NOT NULL,
    field               VARCHAR(150) NOT NULL,   -- lĩnh vực
    agency              VARCHAR(255) NOT NULL,   -- cơ quan giải quyết
    processing_days     INT          NOT NULL,
    fee                 VARCHAR(255),
    legal_basis         TEXT,
    description         TEXT,
    form_schema         JSONB        NOT NULL,   -- form.io JSON schema
    required_documents  JSONB        NOT NULL,   -- [{code,name,required,note}]
    active              BOOLEAN      NOT NULL DEFAULT TRUE,
    version             INT          NOT NULL DEFAULT 1,
    updated_at          TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE applications (
    id                  UUID PRIMARY KEY,
    code                VARCHAR(30)  NOT NULL UNIQUE,    -- mã hồ sơ
    procedure_id        UUID         NOT NULL REFERENCES procedures (id),
    applicant_id        UUID         NOT NULL REFERENCES users (id),
    assignee_id         UUID         REFERENCES users (id),
    status              VARCHAR(30)  NOT NULL CHECK (status IN
                        ('DRAFT', 'SUBMITTED', 'IN_REVIEW', 'SUPPLEMENT_REQUIRED', 'APPROVED', 'REJECTED')),
    form_data           JSONB        NOT NULL DEFAULT '{}'::jsonb,
    officer_note        TEXT,
    submitted_at        TIMESTAMPTZ,
    due_date            DATE,
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX idx_applications_applicant ON applications (applicant_id);
CREATE INDEX idx_applications_status ON applications (status);

CREATE TABLE application_documents (
    id              UUID PRIMARY KEY,
    application_id  UUID         NOT NULL REFERENCES applications (id) ON DELETE CASCADE,
    doc_code        VARCHAR(50)  NOT NULL,       -- loại giấy tờ theo required_documents
    file_name       VARCHAR(255) NOT NULL,
    content_type    VARCHAR(100) NOT NULL,
    size_bytes      BIGINT       NOT NULL,
    storage_key     VARCHAR(500) NOT NULL,
    uploaded_by     UUID         NOT NULL REFERENCES users (id),
    uploaded_at     TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX idx_documents_application ON application_documents (application_id);

CREATE TABLE application_events (
    id              UUID PRIMARY KEY,
    application_id  UUID         NOT NULL REFERENCES applications (id) ON DELETE CASCADE,
    actor_id        UUID         NOT NULL REFERENCES users (id),
    action          VARCHAR(30)  NOT NULL,
    from_status     VARCHAR(30),
    to_status       VARCHAR(30)  NOT NULL,
    comment         TEXT,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX idx_events_application ON application_events (application_id);
