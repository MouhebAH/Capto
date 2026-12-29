-- Captures created before the accounts belong to nobody.
ALTER TABLE capture ADD COLUMN owner_id VARCHAR(255) NOT NULL DEFAULT 'unknown';
ALTER TABLE capture ALTER COLUMN owner_id DROP DEFAULT;

DROP INDEX idx_capture_created_at;
CREATE INDEX idx_capture_owner_created_at ON capture (owner_id, created_at DESC);
