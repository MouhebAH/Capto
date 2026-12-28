CREATE TABLE tracked_engagement (
    engagement_id UUID PRIMARY KEY,
    title         VARCHAR(200),
    due_at        TIMESTAMPTZ,
    open          BOOLEAN NOT NULL,
    revision      BIGINT  NOT NULL,
    version       INTEGER NOT NULL,
    CHECK (NOT open OR (title IS NOT NULL AND due_at IS NOT NULL))
);

CREATE TABLE rappel (
    id              UUID PRIMARY KEY,
    engagement_id   UUID        NOT NULL REFERENCES tracked_engagement (engagement_id),
    send_at         TIMESTAMPTZ NOT NULL,
    next_attempt_at TIMESTAMPTZ NOT NULL,
    status          VARCHAR(10) NOT NULL CHECK (status IN ('PLANNED', 'SENT', 'CANCELLED', 'MISSED')),
    sent_at         TIMESTAMPTZ,
    CHECK ((status = 'SENT') = (sent_at IS NOT NULL))
);

CREATE INDEX idx_rappel_engagement ON rappel (engagement_id);
CREATE INDEX idx_rappel_next_attempt ON rappel (next_attempt_at) WHERE status = 'PLANNED';
