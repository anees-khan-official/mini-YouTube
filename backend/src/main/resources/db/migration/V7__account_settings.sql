ALTER TABLE users ADD COLUMN about VARCHAR(1000);
ALTER TABLE users ADD COLUMN avatar_path VARCHAR(500);
ALTER TABLE users ADD COLUMN save_history BOOLEAN NOT NULL DEFAULT TRUE;
-- Raised to end every earlier login, for example after a password change
ALTER TABLE users ADD COLUMN token_version INTEGER NOT NULL DEFAULT 0;
