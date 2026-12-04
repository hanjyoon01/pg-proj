CREATE TABLE payment (
    payment_key                  VARCHAR(200) PRIMARY KEY,
    order_id                     VARCHAR(64)  NOT NULL UNIQUE,
    order_name                   VARCHAR(100) NOT NULL,
    m_id                         VARCHAR(14)  NOT NULL,
    status                       VARCHAR(20)  NOT NULL
        CHECK (status IN ('READY', 'IN_PROGRESS', 'DONE', 'PARTIAL_CANCELED', 'CANCELED', 'ABORTED', 'EXPIRED')),
    total_amount                 BIGINT       NOT NULL CHECK (total_amount >= 100),
    balance_amount               BIGINT       NOT NULL,
    requested_at                 TIMESTAMPTZ  NOT NULL,
    approved_at                  TIMESTAMPTZ,
    last_transaction_key         VARCHAR(64),
    secret                       VARCHAR(50)  NOT NULL,
    reject_code                  VARCHAR(40)
        CHECK (reject_code IN ('REJECT_CARD_PAYMENT', 'REJECT_CARD_COMPANY')),
    card_issuer_code             VARCHAR(4),
    card_acquirer_code           VARCHAR(4),
    card_number                  VARCHAR(20),
    card_installment_plan_months INTEGER,
    card_approve_no              VARCHAR(8),
    card_type                    VARCHAR(10),
    card_owner_type              VARCHAR(10),
    failure_code                 VARCHAR(100),
    failure_message              VARCHAR(500),
    CONSTRAINT payment_balance_range CHECK (balance_amount BETWEEN 0 AND total_amount),
    CONSTRAINT payment_done_is_approved CHECK (
        status <> 'DONE'
        OR (approved_at IS NOT NULL AND last_transaction_key IS NOT NULL AND card_approve_no IS NOT NULL))
);

CREATE TABLE idempotency_key (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    api_key_hash    CHAR(64)     NOT NULL,
    method          VARCHAR(10)  NOT NULL,
    path            VARCHAR(500) NOT NULL,
    idem_key        VARCHAR(300) NOT NULL,
    request_hash    CHAR(64)     NOT NULL,
    status          VARCHAR(20)  NOT NULL CHECK (status IN ('IN_PROGRESS', 'COMPLETED')),
    response_status INTEGER,
    response_body   TEXT,
    locked_at       TIMESTAMPTZ  NOT NULL,
    expires_at      TIMESTAMPTZ  NOT NULL,
    CONSTRAINT idempotency_key_scope UNIQUE (api_key_hash, method, path, idem_key),
    CONSTRAINT idempotency_key_response CHECK (
        (status = 'IN_PROGRESS' AND response_status IS NULL AND response_body IS NULL)
        OR (status = 'COMPLETED' AND response_status IS NOT NULL AND response_body IS NOT NULL))
);
