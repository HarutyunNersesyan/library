ALTER TABLE books ADD COLUMN checkout_count BIGINT NOT NULL DEFAULT 0;
CREATE TABLE processed_borrow_events (
    event_id UUID PRIMARY KEY,
    processed_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
