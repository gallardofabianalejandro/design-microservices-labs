package com.eshop.monolith.ordering.domain.exception;

/** Hay un checkout en curso con la misma Idempotency-Key. */
public class IdempotencyKeyInProgressException extends RuntimeException {

    public IdempotencyKeyInProgressException(String key) {
        super("Hay un checkout en curso con la Idempotency-Key " + key);
    }
}
