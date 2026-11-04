CREATE TABLE catalog_unique_key (
    unique_key             VARCHAR(350) PRIMARY KEY,
    key_type               VARCHAR(20) NOT NULL,
    normalized_value       VARCHAR(255) NOT NULL,
    product_id             UUID NOT NULL,
    CONSTRAINT uq_catalog_key_type_value UNIQUE (key_type, normalized_value)
);

CREATE INDEX idx_catalog_unique_key_product
    ON catalog_unique_key(product_id, key_type);

CREATE TABLE catalog_outbox (
    event_id               UUID PRIMARY KEY,
    aggregate_id           UUID NOT NULL,
    aggregate_type         VARCHAR(80) NOT NULL,
    event_type             VARCHAR(160) NOT NULL,
    topic                  VARCHAR(160) NOT NULL,
    payload                TEXT NOT NULL,
    status                 VARCHAR(20) NOT NULL,
    attempts               INTEGER NOT NULL DEFAULT 0,
    occurred_at            TIMESTAMP WITH TIME ZONE NOT NULL,
    available_at           TIMESTAMP WITH TIME ZONE NOT NULL,
    created_at             TIMESTAMP WITH TIME ZONE NOT NULL,
    published_at           TIMESTAMP WITH TIME ZONE,
    last_error             VARCHAR(1000)
);

CREATE INDEX idx_catalog_outbox_pending
    ON catalog_outbox(status, available_at, created_at);
