package com.eshop.monolith.ordering.domain.exception;

/** basket-service no respondio a tiempo o esta caido: el cliente puede reintentar con la misma Idempotency-Key. */
public class CartUnavailableException extends RuntimeException {

    public CartUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }

    public CartUnavailableException(String message) {
        super(message);
    }
}
