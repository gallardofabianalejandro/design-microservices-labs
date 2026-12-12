CREATE SCHEMA IF NOT EXISTS basket;

CREATE TABLE basket.cart (
    user_name VARCHAR(100) PRIMARY KEY,
    version   BIGINT NOT NULL DEFAULT 0
);

CREATE TABLE basket.cart_item (
    user_name    VARCHAR(100)   NOT NULL REFERENCES basket.cart (user_name) ON DELETE CASCADE,
    position     INTEGER        NOT NULL,
    product_id   BIGINT         NOT NULL,
    product_name VARCHAR(100)   NOT NULL,
    price        NUMERIC(12, 2) NOT NULL CHECK (price >= 0),
    color        VARCHAR(30)    NOT NULL,
    quantity     INTEGER        NOT NULL CHECK (quantity >= 1),
    PRIMARY KEY (user_name, position)
);
