package com.eshop.monolith.ordering.domain.exception;

/** Alguien modifico el carrito entre la lectura del checkout y el vaciado. */
public class CartChangedException extends RuntimeException {

    public CartChangedException(String message) {
        super(message);
    }
}
