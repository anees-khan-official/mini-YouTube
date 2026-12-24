-- SHA-256 of the file, so the same upload is not stored twice by one user
ALTER TABLE videos ADD COLUMN checksum VARCHAR(64);
CREATE UNIQUE INDEX uq_videos_uploader_checksum ON videos (uploaded_by, checksum);

-- One row per chunked (resumable) upload
CREATE TABLE upload_sessions (
    id                UUID          PRIMARY KEY,
    user_id           BIGINT        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    original_filename VARCHAR(255)  NOT NULL,
    title             VARCHAR(255)  NOT NULL,
    description       TEXT,
    total_size        BIGINT        NOT NULL CHECK (total_size > 0),
    video_id          BIGINT        REFERENCES videos (id) ON DELETE CASCADE,
    created_at        TIMESTAMPTZ   NOT NULL DEFAULT now()
);
CREATE INDEX idx_upload_sessions_user ON upload_sessions (user_id);
