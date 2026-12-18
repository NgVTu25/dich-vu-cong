-- BD_DKTCTV v0.8 – duyệt tài khoản người dân đăng ký (F-OFF-014, QA-36). Đặc tả: DD-API-OFF-007 › Migration V7.
-- Tài khoản đang có (người dân mẫu, cán bộ, quản trị) là ACTIVE; người dân đăng ký mới do ứng dụng ghi PENDING.

ALTER TABLE users
    ADD COLUMN status      VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE'
        CHECK (status IN ('PENDING', 'ACTIVE', 'REJECTED')),
    ADD COLUMN reviewed_by UUID REFERENCES users (id),
    ADD COLUMN reviewed_at TIMESTAMPTZ,
    ADD COLUMN review_note VARCHAR(500);

ALTER TABLE users
    ADD CONSTRAINT users_review_note_required CHECK (status <> 'REJECTED' OR review_note IS NOT NULL);

CREATE INDEX idx_users_status ON users (status);
