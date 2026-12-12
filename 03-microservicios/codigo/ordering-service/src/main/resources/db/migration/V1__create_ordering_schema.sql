CREATE SCHEMA IF NOT EXISTS ordering;

CREATE TABLE ordering.shop_order (
    id              UUID           PRIMARY KEY,
    user_name       VARCHAR(100)   NOT NULL,
    total_price     NUMERIC(12, 2) NOT NULL,
    first_name      VARCHAR(100)   NOT NULL,
    last_name       VARCHAR(100)   NOT NULL,
    email_address   VARCHAR(200)   NOT NULL,
    address_line    VARCHAR(300)   NOT NULL,
    created_at      TIMESTAMPTZ    NOT NULL DEFAULT now(),
    status          VARCHAR(20)    NOT NULL DEFAULT 'PLACED',
    idempotency_key VARCHAR(100),
    request_hash    VARCHAR(64)
);

CREATE INDEX idx_shop_order_user_created ON ordering.shop_order (user_name, created_at);
CREATE UNIQUE INDEX uq_shop_order_user_idempotency
    ON ordering.shop_order (user_name, idempotency_key) WHERE idempotency_key IS NOT NULL;

CREATE TABLE ordering.order_item (
    order_id     UUID           NOT NULL REFERENCES ordering.shop_order (id) ON DELETE CASCADE,
    position     INTEGER        NOT NULL,
    product_id   BIGINT         NOT NULL,
    product_name VARCHAR(100)   NOT NULL,
    price        NUMERIC(12, 2) NOT NULL CHECK (price >= 0),
    color        VARCHAR(30)    NOT NULL,
    quantity     INTEGER        NOT NULL CHECK (quantity >= 1),
    PRIMARY KEY (order_id, position)
);

-- Tabla del IdempotencyStore del starter persistence (queda en public, como flyway_schema_history)
CREATE TABLE public.idempotency_keys (
    key        VARCHAR(255) PRIMARY KEY,
    status     VARCHAR(20)  NOT NULL,
    expires_at TIMESTAMP    NOT NULL
);
