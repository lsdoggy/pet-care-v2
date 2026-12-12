UPDATE notifications
SET next_attempt_at = DATEADD('MINUTE', 1 + MOD(id, 10), CURRENT_TIMESTAMP)
WHERE channel_status IN ('pending', 'failed')
  AND DATEADD('HOUR', 24, created_at) > DATEADD('MINUTE', 1 + MOD(id, 10), CURRENT_TIMESTAMP);

CREATE INDEX idx_notifications_due ON notifications (next_attempt_at, id);
