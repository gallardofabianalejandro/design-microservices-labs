-- Bloqueo optimista del carrito
ALTER TABLE cart ADD COLUMN version BIGINT NOT NULL DEFAULT 0;

-- Pedido con estado, Idempotency-Key y huella de la solicitud que lo creo
ALTER TABLE shop_order ADD COLUMN status VARCHAR(20) NOT NULL DEFAULT 'PLACED';
ALTER TABLE shop_order ADD COLUMN idempotency_key VARCHAR(100);
ALTER TABLE shop_order ADD COLUMN request_hash VARCHAR(64);
CREATE UNIQUE INDEX uq_shop_order_user_idempotency
    ON shop_order (user_name, idempotency_key) WHERE idempotency_key IS NOT NULL;

-- Lineas compradas: precio y nombre del momento de la compra
CREATE TABLE order_item (
    order_id     UUID           NOT NULL REFERENCES shop_order (id) ON DELETE CASCADE,
    position     INTEGER        NOT NULL,
    product_id   BIGINT         NOT NULL,
    product_name VARCHAR(100)   NOT NULL,
    price        NUMERIC(12, 2) NOT NULL CHECK (price >= 0),
    color        VARCHAR(30)    NOT NULL,
    quantity     INTEGER        NOT NULL CHECK (quantity >= 1),
    PRIMARY KEY (order_id, position)
);

-- Tabla del IdempotencyStore del starter persistence
CREATE TABLE idempotency_keys (
    key        VARCHAR(255) PRIMARY KEY,
    status     VARCHAR(20)  NOT NULL,
    expires_at TIMESTAMP    NOT NULL
);
