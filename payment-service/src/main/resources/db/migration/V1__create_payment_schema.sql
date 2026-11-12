CREATE TABLE payments (
    id UUID PRIMARY KEY,
    order_id UUID NOT NULL UNIQUE,
    provider VARCHAR(32) NOT NULL,
    provider_txn_ref VARCHAR(100) NOT NULL UNIQUE,
    provider_payment_id VARCHAR(100) NULL,
    amount BIGINT NOT NULL CHECK (amount > 0),
    currency VARCHAR(3) NOT NULL,
    status VARCHAR(24) NOT NULL CHECK (status IN ('PENDING', 'SUCCEEDED', 'FAILED', 'CANCELLED', 'REFUND_PENDING', 'REFUNDED')),
    payment_url TEXT NOT NULL,
    failure_code VARCHAR(64) NULL,
    idempotency_key UUID NOT NULL UNIQUE,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE payment_command_inbox (
    command_id UUID PRIMARY KEY,
    command_type VARCHAR(64) NOT NULL,
    order_id UUID NOT NULL,
    processed_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE payment_webhook_inbox (
    payload_hash VARCHAR(128) PRIMARY KEY,
    provider VARCHAR(32) NOT NULL,
    provider_txn_ref VARCHAR(100) NOT NULL,
    processed_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE refunds (
    id UUID PRIMARY KEY,
    payment_id UUID NOT NULL REFERENCES payments(id),
    amount BIGINT NOT NULL CHECK (amount > 0),
    status VARCHAR(24) NOT NULL CHECK (status IN ('PENDING', 'SUCCEEDED', 'FAILED')),
    idempotency_key VARCHAR(128) NOT NULL UNIQUE,
    provider_request_id VARCHAR(32) NOT NULL UNIQUE,
    provider_refund_id VARCHAR(100) NULL,
    transaction_type VARCHAR(2) NOT NULL,
    response_code VARCHAR(16) NULL,
    reason VARCHAR(255) NOT NULL,
    created_by VARCHAR(245) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    version BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX idx_refunds_payment_status ON refunds (payment_id, status);

CREATE TABLE payment_outbox (
    id UUID PRIMARY KEY,
    aggregate_id UUID NOT NULL,
    event_type VARCHAR(100) NOT NULL,
    event_version INTEGER NOT NULL,
    topic VARCHAR(160) NOT NULL,
    correlation_id UUID NOT NULL,
    payload TEXT NOT NULL,
    status VARCHAR(16) NOT NULL CHECK (status IN ('PENDING', 'PUBLISHED', 'DEAD')),
    occurred_at TIMESTAMP WITH TIME ZONE NOT NULL,
    available_at TIMESTAMP WITH TIME ZONE NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    published_at TIMESTAMP WITH TIME ZONE NULL,
    attempts INTEGER NOT NULL DEFAULT 0,
    last_error VARCHAR(1000) NULL
);

CREATE INDEX idx_payment_outbox_pending ON payment_outbox (status, available_at, created_at);
