CREATE SEQUENCE domain_event_entry_seq START WITH 1 INCREMENT BY 1;
CREATE SEQUENCE association_value_entry_seq START WITH 1 INCREMENT BY 1;

CREATE TABLE domain_event_entry (
    global_index           BIGINT DEFAULT nextval('domain_event_entry_seq') PRIMARY KEY,
    event_identifier       VARCHAR(255) NOT NULL UNIQUE,
    type                   VARCHAR(255),
    aggregate_identifier   VARCHAR(255) NOT NULL,
    sequence_number        BIGINT NOT NULL,
    payload_type           VARCHAR(255) NOT NULL,
    payload_revision       VARCHAR(255),
    payload                BYTEA NOT NULL,
    meta_data              BYTEA,
    time_stamp             VARCHAR(255) NOT NULL,
    CONSTRAINT uq_domain_event_aggregate_sequence
        UNIQUE (aggregate_identifier, sequence_number)
);

CREATE INDEX idx_domain_event_timestamp
    ON domain_event_entry(time_stamp);

CREATE TABLE snapshot_event_entry (
    event_identifier       VARCHAR(255) PRIMARY KEY,
    type                   VARCHAR(255),
    aggregate_identifier   VARCHAR(255) NOT NULL,
    sequence_number        BIGINT NOT NULL,
    payload_type           VARCHAR(255) NOT NULL,
    payload_revision       VARCHAR(255),
    payload                BYTEA NOT NULL,
    meta_data              BYTEA,
    time_stamp             VARCHAR(255) NOT NULL,
    CONSTRAINT uq_snapshot_aggregate_sequence
        UNIQUE (aggregate_identifier, sequence_number)
);

CREATE TABLE token_entry (
    processor_name         VARCHAR(255) NOT NULL,
    segment                INTEGER NOT NULL,
    token                  BYTEA,
    token_type             VARCHAR(255),
    timestamp              VARCHAR(255) NOT NULL,
    owner                  VARCHAR(255),
    PRIMARY KEY (processor_name, segment)
);

CREATE TABLE saga_entry (
    saga_id                VARCHAR(255) PRIMARY KEY,
    revision               VARCHAR(255),
    saga_type              VARCHAR(255),
    serialized_saga        BYTEA
);

CREATE TABLE association_value_entry (
    id                     BIGINT DEFAULT nextval('association_value_entry_seq') PRIMARY KEY,
    association_key        VARCHAR(255) NOT NULL,
    association_value      VARCHAR(255),
    saga_id                VARCHAR(255) NOT NULL,
    saga_type              VARCHAR(255),
    CONSTRAINT uq_saga_association
        UNIQUE (association_key, association_value, saga_type, saga_id)
);

CREATE INDEX idx_saga_association_lookup
    ON association_value_entry(association_key, association_value, saga_type);

CREATE TABLE dead_letter_entry (
    dead_letter_id         VARCHAR(255) PRIMARY KEY,
    processing_group       VARCHAR(255) NOT NULL,
    sequence_identifier    VARCHAR(255) NOT NULL,
    sequence_index         BIGINT NOT NULL,
    event_identifier       VARCHAR(255) NOT NULL,
    message_type           VARCHAR(255) NOT NULL,
    type                   VARCHAR(255),
    aggregate_identifier   VARCHAR(255),
    sequence_number        BIGINT,
    time_stamp             VARCHAR(255) NOT NULL,
    payload_type           VARCHAR(255) NOT NULL,
    payload_revision       VARCHAR(255),
    payload                BYTEA NOT NULL,
    meta_data              BYTEA,
    token                  BYTEA,
    token_type             VARCHAR(255),
    enqueued_at            TIMESTAMP WITH TIME ZONE NOT NULL,
    last_touched           TIMESTAMP WITH TIME ZONE,
    processing_started     TIMESTAMP WITH TIME ZONE,
    cause_type             VARCHAR(255),
    cause_message          VARCHAR(1023),
    diagnostics            BYTEA,
    CONSTRAINT uq_dead_letter_sequence
        UNIQUE (processing_group, sequence_identifier, sequence_index)
);

CREATE INDEX idx_dead_letter_sequence
    ON dead_letter_entry(processing_group, sequence_identifier);

CREATE INDEX idx_dead_letter_processing
    ON dead_letter_entry(processing_group, processing_started);
