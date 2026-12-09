package com.eshop.monolith.ordering.domain.exception;

/** La Idempotency-Key ya se uso con otra direccion de envio. */
public class IdempotencyKeyReusedException extends RuntimeException {

    public IdempotencyKeyReusedException(String key) {
        super("La Idempotency-Key " + key + " ya se uso con otro pedido");
    }
}
