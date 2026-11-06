CREATE TABLE order_workflow_outbox (
    id UUID PRIMARY KEY,
    order_id UUID NOT NULL,
    action VARCHAR(40) NOT NULL,
    payload TEXT NOT NULL,
    status VARCHAR(20) NOT NULL,
    attempts INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    available_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_order_workflow_action UNIQUE (order_id, action)
);
CREATE INDEX idx_order_workflow_pending ON order_workflow_outbox(status, available_at, created_at);
