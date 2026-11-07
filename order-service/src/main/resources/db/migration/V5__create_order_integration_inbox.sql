CREATE TABLE order_integration_inbox (
    event_id UUID PRIMARY KEY,
    source VARCHAR(255) NOT NULL,
    event_type VARCHAR(255) NOT NULL,
    processed_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_order_inbox_processed_at ON order_integration_inbox(processed_at);
