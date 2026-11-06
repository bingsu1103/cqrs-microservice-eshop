CREATE TABLE order_idempotency_key (
    customer_id VARCHAR(255) NOT NULL,
    idempotency_key VARCHAR(128) NOT NULL,
    order_id UUID NOT NULL UNIQUE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    PRIMARY KEY (customer_id, idempotency_key)
);
