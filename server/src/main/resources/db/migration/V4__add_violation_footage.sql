CREATE TABLE violation_footage (
    id BIGSERIAL PRIMARY KEY,
    violation_id BIGINT NOT NULL REFERENCES violations(id) ON DELETE CASCADE,
    file_path VARCHAR(500) NOT NULL,
    duration_seconds INT NOT NULL DEFAULT 0,
    uploaded_at TIMESTAMP NOT NULL DEFAULT now()
);

CREATE INDEX idx_violation_footage_violation ON violation_footage(violation_id);
