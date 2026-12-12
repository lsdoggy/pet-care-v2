-- Spread the old backlog across ten minutes without renewing expired rows.
UPDATE notifications
SET next_attempt_at = CURRENT_TIMESTAMP + (1 + MOD(id, 10)) * INTERVAL '1 minute'
WHERE channel_status IN ('pending', 'failed')
  AND created_at + INTERVAL '24 hours' > CURRENT_TIMESTAMP + (1 + MOD(id, 10)) * INTERVAL '1 minute';

CREATE INDEX idx_notifications_due ON notifications (next_attempt_at, id)
WHERE channel_status IN ('pending', 'failed') AND next_attempt_at IS NOT NULL;
