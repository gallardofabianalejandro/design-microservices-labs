package com.eshop.monolith.basket.api.rest;

/** If-Match con un valor que no se puede interpretar (400). */
class InvalidPreconditionException extends RuntimeException {

    InvalidPreconditionException(String message) {
        super(message);
    }
}
