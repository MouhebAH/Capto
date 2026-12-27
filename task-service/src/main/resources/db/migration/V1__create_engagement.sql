CREATE TABLE engagement (
    id           UUID PRIMARY KEY,
    title        VARCHAR(200) NOT NULL,
    due_at       TIMESTAMPTZ  NOT NULL,
    priority     VARCHAR(10)  NOT NULL CHECK (priority IN ('LOW', 'MEDIUM', 'HIGH')),
    status       VARCHAR(10)  NOT NULL CHECK (status IN ('OPEN', 'DONE')),
    created_at   TIMESTAMPTZ  NOT NULL,
    completed_at TIMESTAMPTZ,
    version      INTEGER      NOT NULL,
    CHECK ((status = 'DONE') = (completed_at IS NOT NULL))
);

CREATE INDEX idx_engagement_status_due_at ON engagement (status, due_at);
