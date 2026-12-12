ALTER TABLE notifications ADD COLUMN retry_count INT NOT NULL DEFAULT 0 CHECK (retry_count >= 0);
ALTER TABLE notifications ADD COLUMN next_attempt_at TIMESTAMP WITH TIME ZONE;
