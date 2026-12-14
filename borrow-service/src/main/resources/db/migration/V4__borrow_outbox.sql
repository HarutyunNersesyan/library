CREATE TABLE borrow_outbox (
    event_id UUID PRIMARY KEY,
    book_id BIGINT NOT NULL,
    payload TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    published_at TIMESTAMPTZ
);
CREATE INDEX ix_borrow_outbox_pending ON borrow_outbox(created_at) WHERE published_at IS NULL;
