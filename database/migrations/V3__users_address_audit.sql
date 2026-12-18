-- DD-API-CIT-001 / TBL-001: địa chỉ liên hệ (danh mục provinces.open-api.vn v2), cột audit, unique CCCD + email

ALTER TABLE users
    ADD COLUMN province_code  INT,
    ADD COLUMN province_name  VARCHAR(100),
    ADD COLUMN ward_code      INT,
    ADD COLUMN ward_name      VARCHAR(100),
    ADD COLUMN address_detail VARCHAR(255),
    ADD COLUMN created_by     UUID,
    ADD COLUMN updated_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    ADD COLUMN updated_by     UUID;

UPDATE users SET created_by = id, updated_by = id, updated_at = created_at;

ALTER TABLE users
    ALTER COLUMN created_by SET NOT NULL,
    ALTER COLUMN updated_by SET NOT NULL;

CREATE UNIQUE INDEX ux_users_citizen_id ON users (citizen_id);
CREATE UNIQUE INDEX ux_users_email_lower ON users (lower(email));
