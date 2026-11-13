CREATE TABLE order_notification_context (
    order_id UUID PRIMARY KEY,
    order_number VARCHAR(64) NOT NULL,
    recipient_email VARCHAR(320) NOT NULL,
    total_amount BIGINT NOT NULL CHECK (total_amount >= 0),
    currency VARCHAR(3) NOT NULL,
    cancellation_reason VARCHAR(500) NULL
);

CREATE TABLE order_notification_outbox (
    id UUID PRIMARY KEY,
    order_id UUID NOT NULL REFERENCES order_notification_context(order_id),
    event_type VARCHAR(100) NOT NULL,
    payload TEXT NOT NULL,
    status VARCHAR(16) NOT NULL CHECK (status IN ('PENDING', 'PUBLISHED', 'DEAD')),
    attempts INTEGER NOT NULL DEFAULT 0 CHECK (attempts >= 0),
    created_at TIMESTAMPTZ NOT NULL,
    available_at TIMESTAMPTZ NOT NULL,
    published_at TIMESTAMPTZ NULL,
    last_error VARCHAR(1000) NULL,
    CONSTRAINT uq_order_notification_type UNIQUE (order_id, event_type)
);

CREATE INDEX idx_order_notification_outbox_pending
    ON order_notification_outbox (status, available_at, created_at);
