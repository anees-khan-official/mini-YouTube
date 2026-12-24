-- Videos uploaded before categories existed become OTHER; their owners can change it
ALTER TABLE videos ADD COLUMN category VARCHAR(30) NOT NULL DEFAULT 'OTHER';
ALTER TABLE upload_sessions ADD COLUMN category VARCHAR(30) NOT NULL DEFAULT 'OTHER';
CREATE INDEX idx_videos_category ON videos (category, streaming_status, created_at DESC);
