package com.eshop.monolith.basket.domain.exception;

/** Otra operacion modifico el carrito a la vez (detectado por el bloqueo optimista del almacen). */
public class CartConcurrentModificationException extends RuntimeException {

    public CartConcurrentModificationException(String userName) {
        super("El carrito de " + userName + " se modifico en forma concurrente");
    }
}
