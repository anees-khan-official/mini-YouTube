-- A message that is safe to show to the uploader when processing fails
ALTER TABLE videos ADD COLUMN processing_error VARCHAR(500);

-- streaming_status now decides what is public, processing_status tracks FFmpeg
CREATE INDEX idx_videos_public ON videos (streaming_status, created_at DESC);

-- Videos marked ready before HLS existed are processed again; they stay public meanwhile
UPDATE videos SET processing_status = 'PENDING'
WHERE processing_status = 'READY'
  AND NOT EXISTS (SELECT 1 FROM video_streams s WHERE s.video_id = videos.id);
