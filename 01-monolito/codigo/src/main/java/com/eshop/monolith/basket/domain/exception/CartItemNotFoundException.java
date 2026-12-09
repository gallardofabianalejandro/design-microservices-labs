package com.eshop.monolith.basket.domain.exception;

public class CartItemNotFoundException extends RuntimeException {

    public CartItemNotFoundException(long productId) {
        super("El carrito no tiene el producto: " + productId);
    }
}
