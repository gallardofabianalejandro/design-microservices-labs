package com.eshop.payment.domain.exception;

/** La Idempotency-Key ya se uso con otro contenido. */
public class IdempotencyKeyReusedException extends RuntimeException {

    public IdempotencyKeyReusedException(String key) {
        super("La Idempotency-Key " + key + " ya se uso con otro pago");
    }
}
