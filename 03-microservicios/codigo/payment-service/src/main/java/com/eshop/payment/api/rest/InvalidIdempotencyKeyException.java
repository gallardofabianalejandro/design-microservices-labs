package com.eshop.payment.api.rest;

/** La Idempotency-Key viene en blanco o es demasiado larga. */
class InvalidIdempotencyKeyException extends RuntimeException {

    InvalidIdempotencyKeyException() {
        super("La Idempotency-Key debe tener entre 1 y 100 caracteres");
    }
}
