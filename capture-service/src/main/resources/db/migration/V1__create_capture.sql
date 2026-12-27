CREATE TABLE capture (
    id                 UUID PRIMARY KEY,
    text               TEXT        NOT NULL,
    source             VARCHAR(20) NOT NULL CHECK (source IN ('ANNOUNCEMENT', 'EMAIL', 'CHAT', 'OTHER')),
    time_zone          VARCHAR(50) NOT NULL,
    status             VARCHAR(10) NOT NULL CHECK (status IN ('PENDING', 'ANALYZED', 'FAILED')),
    duplicates_checked BOOLEAN     NOT NULL,
    created_at         TIMESTAMPTZ NOT NULL,
    version            INTEGER     NOT NULL
);

CREATE INDEX idx_capture_created_at ON capture (created_at DESC);

CREATE TABLE suggestion (
    id           UUID PRIMARY KEY,
    capture_id   UUID         NOT NULL REFERENCES capture (id) ON DELETE CASCADE,
    position     INTEGER      NOT NULL,
    title        VARCHAR(200) NOT NULL,
    due_at       TIMESTAMPTZ,
    priority     VARCHAR(10)  NOT NULL CHECK (priority IN ('LOW', 'MEDIUM', 'HIGH')),
    duplicate_of UUID,
    status       VARCHAR(10)  NOT NULL CHECK (status IN ('PENDING', 'ACCEPTED', 'REJECTED')),
    edited       BOOLEAN      NOT NULL,
    UNIQUE (capture_id, position)
);
