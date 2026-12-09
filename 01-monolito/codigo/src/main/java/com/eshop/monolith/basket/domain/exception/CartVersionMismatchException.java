package com.eshop.monolith.basket.domain.exception;

/** La version que mando el cliente no es la vigente del carrito (If-Match desactualizado). */
public class CartVersionMismatchException extends RuntimeException {

    public CartVersionMismatchException(long expected, long actual) {
        super("El carrito cambio: version esperada " + expected + ", actual " + actual);
    }
}
