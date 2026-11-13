CREATE TABLE notification_delivery (
    event_id UUID PRIMARY KEY,
    event_type VARCHAR(100) NOT NULL,
    recipient_email VARCHAR(320) NOT NULL,
    template_key VARCHAR(100) NOT NULL,
    template_version INTEGER NOT NULL CHECK (template_version > 0),
    subject VARCHAR(255) NOT NULL,
    text_body TEXT NOT NULL,
    html_body TEXT NOT NULL,
    status VARCHAR(16) NOT NULL CHECK (status IN ('PENDING', 'SENT', 'DEAD')),
    attempts INTEGER NOT NULL DEFAULT 0 CHECK (attempts >= 0),
    next_attempt_at TIMESTAMPTZ NOT NULL,
    last_error VARCHAR(1000) NULL,
    created_at TIMESTAMPTZ NOT NULL,
    sent_at TIMESTAMPTZ NULL,
    version BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX idx_notification_delivery_due
    ON notification_delivery (status, next_attempt_at, created_at);
