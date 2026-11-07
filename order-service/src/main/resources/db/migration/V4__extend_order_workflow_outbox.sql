ALTER TABLE order_workflow_outbox
    ADD COLUMN published_at TIMESTAMP WITH TIME ZONE,
    ADD COLUMN last_error VARCHAR(1000);
