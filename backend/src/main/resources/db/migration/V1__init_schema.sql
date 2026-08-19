-- Core schema for MINT's transfer engine.
--
-- Monetary amounts are NUMERIC (arbitrary precision decimal), never
-- FLOAT/DOUBLE PRECISION — see backend Money.java for why. Every table
-- storing an amount also stores the currency it's denominated in, since a
-- bare number is meaningless without it.

CREATE TABLE accounts (
    id           UUID PRIMARY KEY,
    owner_id     UUID NULL,
    type         VARCHAR(32) NOT NULL,
    currency     VARCHAR(3) NOT NULL,
    status       VARCHAR(16) NOT NULL,
    balance      NUMERIC(19, 4) NOT NULL,
    version      BIGINT NOT NULL,
    created_at   TIMESTAMPTZ NOT NULL,
    CONSTRAINT chk_customer_has_owner
        CHECK ((type = 'CUSTOMER' AND owner_id IS NOT NULL) OR (type <> 'CUSTOMER' AND owner_id IS NULL))
);

CREATE INDEX idx_accounts_owner_id ON accounts (owner_id);

CREATE TABLE ledger_transactions (
    id                          UUID PRIMARY KEY,
    type                        VARCHAR(16) NOT NULL,
    reference                   VARCHAR(255) NOT NULL,
    reversal_of_transaction_id  UUID NULL REFERENCES ledger_transactions (id),
    posted_at                   TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_ledger_transactions_reference ON ledger_transactions (reference);

-- No UPDATE or DELETE grants are issued against this table in application
-- code: the ledger is append-only. See ARCHITECTURE.md#ledger-and-balances.
CREATE TABLE ledger_entries (
    id                     UUID PRIMARY KEY,
    ledger_transaction_id  UUID NOT NULL REFERENCES ledger_transactions (id),
    account_id             UUID NOT NULL REFERENCES accounts (id),
    currency               VARCHAR(3) NOT NULL,
    amount                 NUMERIC(19, 4) NOT NULL,
    posted_at              TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_ledger_entries_transaction_id ON ledger_entries (ledger_transaction_id);
CREATE INDEX idx_ledger_entries_account_currency ON ledger_entries (account_id, currency);

CREATE TABLE fx_quotes (
    id               UUID PRIMARY KEY,
    base_currency    VARCHAR(3) NOT NULL,
    quote_currency   VARCHAR(3) NOT NULL,
    base_amount      NUMERIC(19, 4) NOT NULL,
    rate             NUMERIC(18, 6) NOT NULL,
    quoted_amount    NUMERIC(19, 4) NOT NULL,
    created_at       TIMESTAMPTZ NOT NULL,
    expires_at       TIMESTAMPTZ NOT NULL,
    consumed         BOOLEAN NOT NULL DEFAULT FALSE
);

CREATE TABLE transfers (
    id                    UUID PRIMARY KEY,
    idempotency_key       VARCHAR(255) NOT NULL,
    sender_account_id     UUID NOT NULL REFERENCES accounts (id),
    receiver_account_id   UUID NOT NULL REFERENCES accounts (id),
    requested_amount      NUMERIC(19, 4) NOT NULL,
    requested_currency    VARCHAR(3) NOT NULL,
    fee_amount            NUMERIC(19, 4) NOT NULL,
    fx_quote_id           UUID NULL REFERENCES fx_quotes (id),
    receive_amount        NUMERIC(19, 4) NOT NULL,
    receive_currency      VARCHAR(3) NOT NULL,
    status                VARCHAR(24) NOT NULL,
    failure_reason        TEXT NULL,
    risk_decision_id      UUID NULL,
    ledger_transaction_id UUID NULL REFERENCES ledger_transactions (id),
    created_at            TIMESTAMPTZ NOT NULL,
    updated_at            TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_transfers_sender ON transfers (sender_account_id);
CREATE INDEX idx_transfers_receiver ON transfers (receiver_account_id);
CREATE INDEX idx_transfers_idempotency_key ON transfers (idempotency_key);

CREATE TABLE transfer_attempts (
    id                UUID PRIMARY KEY,
    transfer_id       UUID NOT NULL REFERENCES transfers (id),
    attempt_number    INT NOT NULL,
    resulting_status  VARCHAR(24) NOT NULL,
    failure_reason    TEXT NULL,
    started_at        TIMESTAMPTZ NOT NULL,
    finished_at       TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_transfer_attempts_transfer_id ON transfer_attempts (transfer_id);

CREATE TABLE risk_decisions (
    id            UUID PRIMARY KEY,
    transfer_id   UUID NOT NULL REFERENCES transfers (id),
    score         INT NOT NULL,
    outcome       VARCHAR(16) NOT NULL,
    evaluated_at  TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_risk_decisions_transfer_id ON risk_decisions (transfer_id);

CREATE TABLE risk_factors (
    id                BIGSERIAL PRIMARY KEY,
    risk_decision_id  UUID NOT NULL REFERENCES risk_decisions (id),
    type              VARCHAR(32) NOT NULL,
    score             INT NOT NULL,
    explanation       TEXT NOT NULL
);

CREATE INDEX idx_risk_factors_decision_id ON risk_factors (risk_decision_id);

CREATE TABLE audit_events (
    id            UUID PRIMARY KEY,
    event_type    VARCHAR(64) NOT NULL,
    aggregate_id  UUID NOT NULL,
    occurred_at   TIMESTAMPTZ NOT NULL,
    details       TEXT NOT NULL
);

CREATE INDEX idx_audit_events_aggregate_id ON audit_events (aggregate_id);

-- Backs application.port.IdempotencyStore. The unique primary key on `key`
-- is what makes claim() atomic under concurrent requests: the adapter does
-- `INSERT ... ON CONFLICT (key) DO NOTHING`, and a single subsequent SELECT
-- tells the caller whether its own insert won.
CREATE TABLE idempotency_records (
    key                  VARCHAR(255) PRIMARY KEY,
    request_fingerprint  VARCHAR(64) NOT NULL,
    status               VARCHAR(16) NOT NULL,
    result_reference     VARCHAR(255) NULL,
    created_at           TIMESTAMPTZ NOT NULL,
    expires_at           TIMESTAMPTZ NOT NULL
);
