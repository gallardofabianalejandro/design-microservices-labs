package com.eshop.monolith.ordering.api.rest;

/** La Idempotency-Key no es un UUID (400). */
class InvalidIdempotencyKeyException extends RuntimeException {

    InvalidIdempotencyKeyException(String value) {
        super("La Idempotency-Key debe ser un UUID: " + value);
    }
}
