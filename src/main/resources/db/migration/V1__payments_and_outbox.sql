CREATE TABLE IF NOT EXISTS payments (
    id varchar(255) PRIMARY KEY,
    card_number_encrypted varchar(255) NOT NULL,
    card_holder_name varchar(255) NOT NULL,
    expiry_month varchar(255) NOT NULL,
    expiry_year varchar(255) NOT NULL,
    amount numeric(19,2) NOT NULL,
    currency varchar(255) NOT NULL,
    description varchar(255),
    merchant_id varchar(255) NOT NULL,
    status varchar(64) NOT NULL,
    transaction_reference varchar(128),
    version bigint NOT NULL DEFAULT 0,
    created_at timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP
);

ALTER TABLE payments ADD COLUMN IF NOT EXISTS version bigint NOT NULL DEFAULT 0;
ALTER TABLE payments ALTER COLUMN transaction_reference TYPE varchar(128);
CREATE UNIQUE INDEX IF NOT EXISTS uk_payments_transaction_reference
    ON payments(transaction_reference) WHERE transaction_reference IS NOT NULL;
CREATE INDEX IF NOT EXISTS idx_payments_status_created_at ON payments(status, created_at);
CREATE INDEX IF NOT EXISTS idx_payments_merchant_created_at ON payments(merchant_id, created_at);

CREATE TABLE IF NOT EXISTS outbox_events (
    id varchar(255) PRIMARY KEY,
    destination varchar(16) NOT NULL,
    message_key varchar(128) NOT NULL,
    payload text NOT NULL,
    attempts integer NOT NULL DEFAULT 0,
    next_attempt_at timestamp NOT NULL,
    published_at timestamp,
    created_at timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX IF NOT EXISTS idx_outbox_pending ON outbox_events(published_at, next_attempt_at);
