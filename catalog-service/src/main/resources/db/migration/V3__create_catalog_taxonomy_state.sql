CREATE TABLE catalog_taxonomy_state (
    taxonomy_id     UUID PRIMARY KEY,
    taxonomy_type   VARCHAR(20) NOT NULL,
    status          VARCHAR(20) NOT NULL
);

CREATE INDEX idx_catalog_taxonomy_type_status
    ON catalog_taxonomy_state(taxonomy_type, status);
