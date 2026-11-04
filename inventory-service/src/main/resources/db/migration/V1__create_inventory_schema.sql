CREATE TABLE inventory_items (
    sku_id UUID PRIMARY KEY,
    on_hand BIGINT NOT NULL CHECK (on_hand >= 0),
    reserved BIGINT NOT NULL CHECK (reserved >= 0 AND reserved <= on_hand),
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);

CREATE TABLE stock_reservations (
    id UUID PRIMARY KEY,
    order_id UUID NOT NULL,
    sku_id UUID NOT NULL REFERENCES inventory_items(sku_id),
    quantity BIGINT NOT NULL CHECK (quantity > 0),
    status VARCHAR(24) NOT NULL CHECK (status IN ('ACTIVE', 'RELEASED', 'CONFIRMED')),
    expires_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uk_stock_reservation_order_sku UNIQUE (order_id, sku_id)
);

CREATE INDEX idx_stock_reservation_expiry
    ON stock_reservations (status, expires_at);

CREATE TABLE stock_ledger (
    id UUID PRIMARY KEY,
    sku_id UUID NOT NULL,
    reservation_id UUID NULL,
    operation VARCHAR(24) NOT NULL CHECK (operation IN ('ADJUST', 'RESERVE', 'RELEASE', 'CONFIRM')),
    delta_on_hand BIGINT NOT NULL,
    delta_reserved BIGINT NOT NULL,
    on_hand_after BIGINT NOT NULL CHECK (on_hand_after >= 0),
    reserved_after BIGINT NOT NULL CHECK (reserved_after >= 0),
    reason VARCHAR(500) NOT NULL,
    idempotency_key VARCHAR(128) NULL,
    actor_id VARCHAR(255) NOT NULL,
    correlation_id UUID NOT NULL,
    occurred_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uk_stock_ledger_idempotency UNIQUE (idempotency_key)
);

CREATE INDEX idx_stock_ledger_sku_time ON stock_ledger (sku_id, occurred_at DESC);

CREATE TABLE inventory_outbox (
    id UUID PRIMARY KEY,
    aggregate_id UUID NOT NULL,
    event_type VARCHAR(100) NOT NULL,
    event_version INTEGER NOT NULL,
    topic VARCHAR(160) NOT NULL,
    correlation_id UUID NOT NULL,
    payload TEXT NOT NULL,
    status VARCHAR(16) NOT NULL CHECK (status IN ('PENDING', 'PUBLISHED', 'DEAD')),
    occurred_at TIMESTAMPTZ NOT NULL,
    available_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    published_at TIMESTAMPTZ NULL,
    attempts INTEGER NOT NULL DEFAULT 0,
    last_error VARCHAR(1000) NULL
);

CREATE INDEX idx_inventory_outbox_pending
    ON inventory_outbox (status, available_at, created_at);
