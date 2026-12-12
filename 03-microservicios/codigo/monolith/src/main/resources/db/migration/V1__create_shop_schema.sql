CREATE TABLE product (
    id          BIGINT         PRIMARY KEY,
    name        VARCHAR(100)   NOT NULL,
    description VARCHAR(500)   NOT NULL,
    price       NUMERIC(12, 2) NOT NULL CHECK (price >= 0),
    image_url   VARCHAR(200)   NOT NULL
);

CREATE TABLE cart (
    user_name VARCHAR(100) PRIMARY KEY
);

CREATE TABLE cart_item (
    user_name    VARCHAR(100)   NOT NULL REFERENCES cart (user_name) ON DELETE CASCADE,
    position     INTEGER        NOT NULL,
    product_id   BIGINT         NOT NULL,
    product_name VARCHAR(100)   NOT NULL,
    price        NUMERIC(12, 2) NOT NULL CHECK (price >= 0),
    color        VARCHAR(30)    NOT NULL,
    quantity     INTEGER        NOT NULL CHECK (quantity >= 1),
    PRIMARY KEY (user_name, position)
);

CREATE TABLE shop_order (
    id            UUID           PRIMARY KEY,
    user_name     VARCHAR(100)   NOT NULL,
    total_price   NUMERIC(12, 2) NOT NULL,
    first_name    VARCHAR(100)   NOT NULL,
    last_name     VARCHAR(100)   NOT NULL,
    email_address VARCHAR(200)   NOT NULL,
    address_line  VARCHAR(300)   NOT NULL,
    created_at    TIMESTAMPTZ    NOT NULL DEFAULT now()
);

CREATE INDEX idx_shop_order_user_created ON shop_order (user_name, created_at);
