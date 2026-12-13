CREATE SCHEMA IF NOT EXISTS stock;

CREATE TABLE stock.stock_items (
    product_id BIGINT      PRIMARY KEY,
    available  INTEGER     NOT NULL CHECK (available >= 0),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE stock.reservations (
    id              UUID         PRIMARY KEY,
    order_id        UUID         NOT NULL UNIQUE,
    idempotency_key VARCHAR(200) NOT NULL UNIQUE,
    request_hash    VARCHAR(64)  NOT NULL,
    status          VARCHAR(20)  NOT NULL CHECK (status IN ('RESERVED', 'RELEASED', 'COMMITTED')),
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE stock.reservation_lines (
    reservation_id UUID    NOT NULL REFERENCES stock.reservations (id) ON DELETE CASCADE,
    product_id     BIGINT  NOT NULL REFERENCES stock.stock_items (product_id),
    quantity       INTEGER NOT NULL CHECK (quantity >= 1),
    PRIMARY KEY (reservation_id, product_id)
);
