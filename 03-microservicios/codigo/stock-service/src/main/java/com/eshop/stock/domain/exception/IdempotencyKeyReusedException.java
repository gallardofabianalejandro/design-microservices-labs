package com.eshop.stock.domain.exception;

/** La Idempotency-Key ya se uso con otro cuerpo. */
public class IdempotencyKeyReusedException extends RuntimeException {

    public IdempotencyKeyReusedException(String key) {
        super("La Idempotency-Key " + key + " ya se uso con otra reserva");
    }
}
