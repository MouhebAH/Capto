-- Engagements created before the accounts belong to nobody.
ALTER TABLE engagement ADD COLUMN owner_id VARCHAR(255) NOT NULL DEFAULT 'unknown';
ALTER TABLE engagement ALTER COLUMN owner_id DROP DEFAULT;

DROP INDEX idx_engagement_status_due_at;
CREATE INDEX idx_engagement_owner_status_due_at ON engagement (owner_id, status, due_at);
