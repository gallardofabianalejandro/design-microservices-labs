-- Tabla del IdempotencyStore del starter persistence (queda en public, como flyway_schema_history)
CREATE TABLE public.idempotency_keys (
    key        VARCHAR(255) PRIMARY KEY,
    status     VARCHAR(20)  NOT NULL,
    expires_at TIMESTAMP    NOT NULL
);
