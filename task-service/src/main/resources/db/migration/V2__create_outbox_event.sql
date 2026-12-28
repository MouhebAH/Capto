CREATE TABLE outbox_event (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    routing_key VARCHAR(100) NOT NULL,
    payload     TEXT         NOT NULL
);
