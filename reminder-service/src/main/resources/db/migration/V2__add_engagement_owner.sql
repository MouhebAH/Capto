-- Engagements received before the accounts have no address to write to, so their reminders are cancelled.
ALTER TABLE tracked_engagement ADD COLUMN owner_id VARCHAR(255);
ALTER TABLE tracked_engagement ADD COLUMN owner_email VARCHAR(255);

UPDATE rappel SET status = 'CANCELLED' WHERE status = 'PLANNED';
UPDATE tracked_engagement SET open = FALSE;

ALTER TABLE tracked_engagement
    ADD CHECK (NOT open OR (owner_id IS NOT NULL AND owner_email IS NOT NULL));

CREATE INDEX idx_tracked_engagement_owner ON tracked_engagement (owner_id);
