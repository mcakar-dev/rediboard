CREATE TABLE IF NOT EXISTS saved_views (
    id VARCHAR(128) PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    instance_id VARCHAR(128) NOT NULL,
    database_index INT NOT NULL,
    pattern VARCHAR(512) NOT NULL,
    exclude_pattern VARCHAR(512),
    key_type VARCHAR(32),
    columns_csv VARCHAR(512) NOT NULL,
    created_at TIMESTAMP NOT NULL
);
