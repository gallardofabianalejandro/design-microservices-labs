-- Read model de ventas (alimentado por OrderPlaced) e inbox del consumidor: marca de evento procesado en la misma transaccion que el efecto.
CREATE TABLE catalog.product_sales (
    product_id BIGINT PRIMARY KEY,
    units      BIGINT NOT NULL CHECK (units >= 0)
);

CREATE TABLE public.inbox (
    consumer    VARCHAR(100) NOT NULL,
    source      VARCHAR(100) NOT NULL,
    event_id    VARCHAR(255) NOT NULL,
    received_at TIMESTAMP    NOT NULL DEFAULT now(),
    PRIMARY KEY (consumer, source, event_id)
);
