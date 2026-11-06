CREATE SEQUENCE domain_event_entry_seq START WITH 1 INCREMENT BY 1;
CREATE SEQUENCE association_value_entry_seq START WITH 1 INCREMENT BY 1;

CREATE TABLE domain_event_entry (
    global_index BIGINT DEFAULT nextval('domain_event_entry_seq') PRIMARY KEY,
    event_identifier VARCHAR(255) NOT NULL UNIQUE,
    type VARCHAR(255),
    aggregate_identifier VARCHAR(255) NOT NULL,
    sequence_number BIGINT NOT NULL,
    payload_type VARCHAR(255) NOT NULL,
    payload_revision VARCHAR(255),
    payload BYTEA NOT NULL,
    meta_data BYTEA,
    time_stamp VARCHAR(255) NOT NULL,
    CONSTRAINT uq_order_event_aggregate_sequence UNIQUE (aggregate_identifier, sequence_number)
);
CREATE INDEX idx_order_event_timestamp ON domain_event_entry(time_stamp);

CREATE TABLE snapshot_event_entry (
    event_identifier VARCHAR(255) PRIMARY KEY,
    type VARCHAR(255),
    aggregate_identifier VARCHAR(255) NOT NULL,
    sequence_number BIGINT NOT NULL,
    payload_type VARCHAR(255) NOT NULL,
    payload_revision VARCHAR(255),
    payload BYTEA NOT NULL,
    meta_data BYTEA,
    time_stamp VARCHAR(255) NOT NULL,
    CONSTRAINT uq_order_snapshot_aggregate_sequence UNIQUE (aggregate_identifier, sequence_number)
);

CREATE TABLE token_entry (
    processor_name VARCHAR(255) NOT NULL,
    segment INTEGER NOT NULL,
    token BYTEA,
    token_type VARCHAR(255),
    timestamp VARCHAR(255) NOT NULL,
    owner VARCHAR(255),
    PRIMARY KEY (processor_name, segment)
);

CREATE TABLE saga_entry (
    saga_id VARCHAR(255) PRIMARY KEY,
    revision VARCHAR(255),
    saga_type VARCHAR(255),
    serialized_saga BYTEA
);

CREATE TABLE association_value_entry (
    id BIGINT DEFAULT nextval('association_value_entry_seq') PRIMARY KEY,
    association_key VARCHAR(255) NOT NULL,
    association_value VARCHAR(255),
    saga_id VARCHAR(255) NOT NULL,
    saga_type VARCHAR(255),
    CONSTRAINT uq_order_saga_association UNIQUE (association_key, association_value, saga_type, saga_id)
);
CREATE INDEX idx_order_saga_lookup ON association_value_entry(association_key, association_value, saga_type);
