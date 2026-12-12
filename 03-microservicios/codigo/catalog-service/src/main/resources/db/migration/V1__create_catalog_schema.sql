CREATE SCHEMA IF NOT EXISTS catalog;

CREATE TABLE catalog.product (
    id          BIGINT         PRIMARY KEY,
    name        VARCHAR(100)   NOT NULL,
    description VARCHAR(500)   NOT NULL,
    price       NUMERIC(12, 2) NOT NULL CHECK (price >= 0),
    image_url   VARCHAR(200)   NOT NULL
);
