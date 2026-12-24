-- Where an account stopped in a video, so it can go on from there
CREATE TABLE watch_positions (
    user_id    BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    video_id   BIGINT      NOT NULL REFERENCES videos (id) ON DELETE CASCADE,
    seconds    BIGINT      NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (user_id, video_id)
);
CREATE INDEX idx_watch_positions_video ON watch_positions (video_id);
