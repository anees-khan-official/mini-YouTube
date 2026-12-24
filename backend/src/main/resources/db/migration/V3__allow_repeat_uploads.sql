-- The same file may be uploaded any number of times, so the duplicate check is removed
DROP INDEX uq_videos_uploader_checksum;
ALTER TABLE videos DROP COLUMN checksum;
