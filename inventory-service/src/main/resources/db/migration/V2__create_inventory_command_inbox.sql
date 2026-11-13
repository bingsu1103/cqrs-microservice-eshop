CREATE TABLE inventory_command_inbox (
    command_id UUID PRIMARY KEY,
    command_type VARCHAR(64) NOT NULL,
    order_id UUID NOT NULL,
    processed_at TIMESTAMPTZ NOT NULL
);
