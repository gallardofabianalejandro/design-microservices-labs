package com.eshop.monolith.ordering.domain.exception;

public class EmptyCartException extends RuntimeException {

    public EmptyCartException(String userName) {
        super("El carrito de " + userName + " esta vacio");
    }
}
