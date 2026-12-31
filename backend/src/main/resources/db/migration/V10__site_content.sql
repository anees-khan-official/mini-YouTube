-- Texts of the website that an admin can edit: the content is a JSON document, one row per name
CREATE TABLE site_settings (
    name       VARCHAR(50) PRIMARY KEY,
    content    TEXT        NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
